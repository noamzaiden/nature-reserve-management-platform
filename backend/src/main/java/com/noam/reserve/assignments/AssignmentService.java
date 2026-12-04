package com.noam.reserve.assignments;

import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventLog;
import com.noam.reserve.events.EventLogRepository;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.rangers.RangerStatusService;
import com.noam.reserve.rangers.StatusSource;
import com.noam.reserve.users.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

// The only place where assignments change. Each change keeps the assignment, the event,
// the ranger's status, and the event history consistent, then announces itself.
@Service
public class AssignmentService {

    private final EventAssignmentRepository assignmentRepository;
    private final RangerRepository rangerRepository;
    private final RangerStatusService rangerStatusService;
    private final EventLogRepository eventLogRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final long offerTimeoutMinutes;

    public AssignmentService(EventAssignmentRepository assignmentRepository, RangerRepository rangerRepository,
                             RangerStatusService rangerStatusService,
                             EventLogRepository eventLogRepository, ApplicationEventPublisher eventPublisher,
                             @Value("${app.assignments.offer-timeout-minutes:10}") long offerTimeoutMinutes) {
        this.assignmentRepository = assignmentRepository;
        this.rangerRepository = rangerRepository;
        this.rangerStatusService = rangerStatusService;
        this.eventLogRepository = eventLogRepository;
        this.eventPublisher = eventPublisher;
        this.offerTimeoutMinutes = offerTimeoutMinutes;
    }

    // Manager actions

    // rangers with the app get an offer to answer; rangers without it are dispatched by phone, so it is accepted right away
    @Transactional
    public void offer(Event event, Long rangerId, String instructions, User manager) {
        if (event.getStatus() == EventStatus.CLOSED) {
            throw new IllegalArgumentException("Closed events cannot be assigned. Reopen the event first.");
        }
        Ranger ranger = rangerRepository.findWithReserveById(rangerId)
                .orElseThrow(() -> new NotFoundException("Ranger not found: " + rangerId));
        if (!ranger.getReserve().getId().equals(event.getReserve().getId())) {
            throw new IllegalArgumentException("This ranger works in a different reserve");
        }

        EventAssignment current = event.getCurrentAssignment();
        if (current != null && current.isOpen() && current.getRanger().getId().equals(rangerId)) {
            return;
        }
        if (ranger.getStatus() != RangerStatus.AVAILABLE) {
            throw new ConflictException(ranger.getFullName() + " is " + ranger.getStatus().label()
                    + ". Only available rangers can be sent.");
        }
        if (assignmentRepository.existsByRangerIdAndStatusIn(rangerId, AssignmentStatus.OPEN)) {
            throw new ConflictException(ranger.getFullName() + " already has an assignment waiting for an answer");
        }
        if (current != null && current.isOpen()) {
            cancel(current, manager, "Reassigned to " + ranger.getFullName());
            // the cancellation must reach the database before the new open assignment is inserted
            assignmentRepository.flush();
        }

        EventAssignment assignment = assignmentRepository.save(new EventAssignment(event, ranger, manager, normalize(instructions)));
        event.setCurrentAssignment(assignment);
        log(event, "ASSIGNMENT_OFFERED", ranger.getFullName(), manager);
        publish(assignment, null, manager);

        if (!ranger.hasAppAccount()) {
            accept(assignment, manager);
        }
    }

    @Transactional
    public void cancelCurrent(Event event, User manager) {
        EventAssignment current = event.getCurrentAssignment();
        if (current != null && current.isOpen()) {
            cancel(current, manager, null);
        }
    }

    // Ranger actions

    @Transactional
    public EventAssignment acceptByRanger(Long assignmentId, Ranger ranger) {
        EventAssignment assignment = loadOwnOpen(assignmentId, ranger, AssignmentStatus.PENDING);
        if (ranger.getStatus() == RangerStatus.OFF_DUTY) {
            throw new ConflictException("Start your shift before accepting an assignment");
        }
        accept(assignment, ranger.getUser());
        return assignment;
    }

    @Transactional
    public EventAssignment declineByRanger(Long assignmentId, Ranger ranger, String reason) {
        EventAssignment assignment = loadOwnOpen(assignmentId, ranger, AssignmentStatus.PENDING);
        decline(assignment, ranger.getUser(), requireText(reason, "Tell your manager why you cannot take it"));
        return assignment;
    }

    // finishing the work closes the event, so travelers see it as handled
    @Transactional
    public EventAssignment completeByRanger(Long assignmentId, Ranger ranger, String note) {
        EventAssignment assignment = loadOwnOpen(assignmentId, ranger, AssignmentStatus.ACCEPTED);
        AssignmentStatus previous = assignment.getStatus();
        Event event = assignment.getEvent();
        assignment.finish(AssignmentStatus.COMPLETED, normalize(note));
        freeRanger(assignment.getRanger());
        closeEvent(event, ranger.getUser());
        log(event, "ASSIGNMENT_COMPLETED", withNote(ranger.getFullName(), assignment.getResponseNote()), ranger.getUser());
        publish(assignment, previous, ranger.getUser());
        return assignment;
    }

    // the ranger hands the event back, for example when they need help or another task is more urgent
    @Transactional
    public EventAssignment releaseByRanger(Long assignmentId, Ranger ranger, String reason) {
        EventAssignment assignment = loadOwnOpen(assignmentId, ranger, AssignmentStatus.ACCEPTED);
        AssignmentStatus previous = assignment.getStatus();
        assignment.finish(AssignmentStatus.RELEASED, requireText(reason, "Tell your manager why you are handing it back"));
        detach(assignment);
        freeRanger(assignment.getRanger());
        reopenEvent(assignment.getEvent(), ranger.getUser());
        log(assignment.getEvent(), "ASSIGNMENT_RELEASED", withNote(ranger.getFullName(), assignment.getResponseNote()), ranger.getUser());
        publish(assignment, previous, ranger.getUser());
        return assignment;
    }

    // a ranger who goes off shift or unavailable does not keep an offer waiting
    @Transactional
    public void withdrawPendingOffer(Ranger ranger, User actor, String reason) {
        assignmentRepository.findFirstByRangerIdAndStatusIn(ranger.getId(), List.of(AssignmentStatus.PENDING))
                .ifPresent(assignment -> decline(assignment, actor, reason));
    }

    // Event lifecycle

    // closing completes the work in progress or cancels a waiting offer; a reopened event starts unassigned
    @Transactional
    public void onEventStatusChanged(Event event, EventStatus previousStatus, User actor) {
        EventAssignment current = event.getCurrentAssignment();
        if (event.getStatus() == EventStatus.CLOSED && current != null && current.isOpen()) {
            if (current.getStatus() == AssignmentStatus.PENDING) {
                cancel(current, actor, "The event was closed");
                return;
            }
            current.finish(AssignmentStatus.COMPLETED, "Closed by " + actor.getName());
            freeRanger(current.getRanger());
            log(event, "ASSIGNMENT_COMPLETED", withNote(current.getRanger().getFullName(), current.getResponseNote()), actor);
            publish(current, AssignmentStatus.ACCEPTED, actor);
        } else if (previousStatus == EventStatus.CLOSED && event.getStatus() != EventStatus.CLOSED) {
            event.setCurrentAssignment(null);
        }
    }

    @Transactional
    public void onEventDeleted(Event event) {
        EventAssignment current = event.getCurrentAssignment();
        if (current != null && current.getStatus() == AssignmentStatus.ACCEPTED) {
            freeRanger(current.getRanger());
        }
    }

    // Offers nobody answered

    @Scheduled(fixedDelayString = "${app.assignments.expiry-check-ms:60000}", initialDelay = 30_000)
    @Transactional
    public int expireStaleOffers() {
        Instant cutoff = Instant.now().minus(offerTimeoutMinutes, ChronoUnit.MINUTES);
        List<EventAssignment> stale = assignmentRepository.findByStatusAndOfferedAtBefore(AssignmentStatus.PENDING, cutoff);
        for (EventAssignment assignment : stale) {
            assignment.finish(AssignmentStatus.EXPIRED, "No answer within " + offerTimeoutMinutes + " minutes");
            detach(assignment);
            log(assignment.getEvent(), "ASSIGNMENT_EXPIRED", assignment.getRanger().getFullName(), null);
            publish(assignment, AssignmentStatus.PENDING, null);
        }
        return stale.size();
    }

    // Queries used by other services

    @Transactional(readOnly = true)
    public Optional<EventAssignment> findOpenFor(Ranger ranger) {
        return assignmentRepository.findFirstByRangerIdAndStatusIn(ranger.getId(), AssignmentStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public boolean isHandlingAnEvent(Ranger ranger) {
        return assignmentRepository.existsByRangerIdAndStatusIn(ranger.getId(), List.of(AssignmentStatus.ACCEPTED));
    }

    // Helper methods
    private void accept(EventAssignment assignment, User actor) {
        Event event = assignment.getEvent();
        assignment.accept();
        rangerStatusService.change(assignment.getRanger(), RangerStatus.ON_ASSIGNMENT, StatusSource.SYSTEM);
        if (event.getStatus() == EventStatus.OPEN) {
            event.setStatus(EventStatus.IN_PROGRESS);
            log(event, "STATUS_UPDATED", "OPEN to IN_PROGRESS", actor);
        }
        log(event, "ASSIGNMENT_ACCEPTED", assignment.getRanger().getFullName(), actor);
        publish(assignment, AssignmentStatus.PENDING, actor);
    }

    private void decline(EventAssignment assignment, User actor, String reason) {
        assignment.finish(AssignmentStatus.DECLINED, reason);
        detach(assignment);
        log(assignment.getEvent(), "ASSIGNMENT_DECLINED", withNote(assignment.getRanger().getFullName(), reason), actor);
        publish(assignment, AssignmentStatus.PENDING, actor);
    }

    private void cancel(EventAssignment assignment, User actor, String reason) {
        AssignmentStatus previous = assignment.getStatus();
        assignment.finish(AssignmentStatus.CANCELLED, reason);
        detach(assignment);
        if (previous == AssignmentStatus.ACCEPTED) {
            freeRanger(assignment.getRanger());
            reopenEvent(assignment.getEvent(), actor);
        }
        log(assignment.getEvent(), "ASSIGNMENT_CANCELLED", withNote(assignment.getRanger().getFullName(), reason), actor);
        publish(assignment, previous, actor);
    }

    private EventAssignment loadOwnOpen(Long assignmentId, Ranger ranger, AssignmentStatus expected) {
        EventAssignment assignment = assignmentRepository.findWithDetailsById(assignmentId)
                .orElseThrow(() -> new NotFoundException("Assignment not found: " + assignmentId));
        if (!assignment.getRanger().getId().equals(ranger.getId())) {
            throw new AccessDeniedException("This assignment belongs to another ranger");
        }
        if (assignment.getStatus() != expected) {
            throw new ConflictException(expected == AssignmentStatus.PENDING
                    ? "This assignment is no longer waiting for your answer"
                    : "You are not working on this assignment");
        }
        return assignment;
    }

    private void detach(EventAssignment assignment) {
        Event event = assignment.getEvent();
        if (event.getCurrentAssignment() != null && event.getCurrentAssignment().getId().equals(assignment.getId())) {
            event.setCurrentAssignment(null);
        }
    }

    // only a status that came from the work is undone; a ranger marked busy or off duty stays that way
    private void freeRanger(Ranger ranger) {
        if (ranger.getStatus() == RangerStatus.ON_ASSIGNMENT) {
            rangerStatusService.change(ranger, RangerStatus.AVAILABLE, StatusSource.SYSTEM);
        }
    }

    private void reopenEvent(Event event, User actor) {
        if (event.getStatus() == EventStatus.IN_PROGRESS) {
            event.setStatus(EventStatus.OPEN);
            log(event, "STATUS_UPDATED", "IN_PROGRESS to OPEN", actor);
        }
    }

    private void closeEvent(Event event, User actor) {
        EventStatus previous = event.getStatus();
        event.setStatus(EventStatus.CLOSED);
        event.setClosedAt(Instant.now());
        log(event, "STATUS_UPDATED", previous.name() + " to CLOSED", actor);
    }

    private void log(Event event, String action, String note, User actor) {
        eventLogRepository.save(new EventLog(event, action, note, actor));
    }

    private void publish(EventAssignment assignment, AssignmentStatus previous, User actor) {
        eventPublisher.publishEvent(new AssignmentChangedEvent(
                assignment.getId(),
                assignment.getEvent().getId(),
                assignment.getRanger().getId(),
                previous,
                assignment.getStatus(),
                actor == null ? null : actor.getId()
        ));
    }

    private String withNote(String name, String note) {
        return note == null || note.isBlank() ? name : name + ": " + note;
    }

    private String requireText(String value, String message) {
        String text = normalize(value);
        if (text == null) {
            throw new IllegalArgumentException(message);
        }
        if (text.length() > 500) {
            throw new IllegalArgumentException("Keep the note under 500 characters");
        }
        return text;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
