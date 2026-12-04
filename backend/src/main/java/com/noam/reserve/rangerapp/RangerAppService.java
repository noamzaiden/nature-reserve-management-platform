package com.noam.reserve.rangerapp;

import com.noam.reserve.assignments.AssignmentService;
import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.assignments.EventAssignment;
import com.noam.reserve.assignments.EventAssignmentRepository;
import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.events.Event;
import com.noam.reserve.notifications.NotificationService;
import com.noam.reserve.rangerapp.dto.RangerMeDto;
import com.noam.reserve.rangerapp.dto.RangerTaskDto;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.rangers.RangerStatusService;
import com.noam.reserve.rangers.StatusSource;
import com.noam.reserve.reserves.Reserve;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

// What a ranger does from the app: run their shift, set availability, and answer and work on assignments
@Service
public class RangerAppService {

    private final CurrentRangerService currentRangerService;
    private final AssignmentService assignmentService;
    private final EventAssignmentRepository assignmentRepository;
    private final RangerStatusService rangerStatusService;
    private final NotificationService notificationService;
    private final long offerTimeoutMinutes;

    public RangerAppService(CurrentRangerService currentRangerService, AssignmentService assignmentService,
                            EventAssignmentRepository assignmentRepository, RangerStatusService rangerStatusService,
                            NotificationService notificationService,
                            @Value("${app.assignments.offer-timeout-minutes:10}") long offerTimeoutMinutes) {
        this.currentRangerService = currentRangerService;
        this.assignmentService = assignmentService;
        this.assignmentRepository = assignmentRepository;
        this.rangerStatusService = rangerStatusService;
        this.notificationService = notificationService;
        this.offerTimeoutMinutes = offerTimeoutMinutes;
    }

    @Transactional
    public RangerMeDto getMe() {
        return toMe(currentRangerService.getRequiredRanger());
    }

    // Shift and availability

    // starting a shift makes the ranger available, unless they are still handling a report
    @Transactional
    public RangerMeDto startShift() {
        Ranger ranger = currentRangerService.getRequiredRanger();
        RangerStatus status = assignmentService.isHandlingAnEvent(ranger) ? RangerStatus.ON_ASSIGNMENT : RangerStatus.AVAILABLE;
        rangerStatusService.change(ranger, status, StatusSource.RANGER);
        return toMe(ranger);
    }

    @Transactional
    public RangerMeDto endShift() {
        Ranger ranger = currentRangerService.getRequiredRanger();
        if (ranger.getStatus() == RangerStatus.OFF_DUTY) {
            return toMe(ranger);
        }
        rejectWhileHandling(ranger, "Finish or hand back your current report before ending your shift");
        assignmentService.withdrawPendingOffer(ranger, ranger.getUser(), "Ended their shift");
        rangerStatusService.change(ranger, RangerStatus.OFF_DUTY, StatusSource.RANGER);
        return toMe(ranger);
    }

    @Transactional
    public RangerMeDto setAvailability(boolean available) {
        Ranger ranger = currentRangerService.getRequiredRanger();
        if (!ranger.getStatus().isOnShift()) {
            throw new ConflictException("Start your shift first");
        }
        rejectWhileHandling(ranger, "You are on a report. Finish or hand it back first.");
        if (!available) {
            assignmentService.withdrawPendingOffer(ranger, ranger.getUser(), "Marked themselves unavailable");
        }
        rangerStatusService.change(ranger, available ? RangerStatus.AVAILABLE : RangerStatus.BUSY, StatusSource.RANGER);
        return toMe(ranger);
    }

    // Assignments

    @Transactional
    public RangerMeDto accept(Long assignmentId) {
        Ranger ranger = currentRangerService.getRequiredRanger();
        assignmentService.acceptByRanger(assignmentId, ranger);
        return toMe(ranger);
    }

    @Transactional
    public RangerMeDto decline(Long assignmentId, String reason) {
        Ranger ranger = currentRangerService.getRequiredRanger();
        assignmentService.declineByRanger(assignmentId, ranger, reason);
        return toMe(ranger);
    }

    @Transactional
    public RangerMeDto complete(Long assignmentId, String note) {
        Ranger ranger = currentRangerService.getRequiredRanger();
        assignmentService.completeByRanger(assignmentId, ranger, note);
        return toMe(ranger);
    }

    @Transactional
    public RangerMeDto release(Long assignmentId, String reason) {
        Ranger ranger = currentRangerService.getRequiredRanger();
        assignmentService.releaseByRanger(assignmentId, ranger, reason);
        return toMe(ranger);
    }

    @Transactional
    public List<RangerTaskDto> getMyAssignments() {
        Ranger ranger = currentRangerService.getRequiredRanger();
        return assignmentRepository.findTop30ByRangerIdOrderByOfferedAtDesc(ranger.getId()).stream()
                .map(this::toTask)
                .toList();
    }

    // Helper methods
    private void rejectWhileHandling(Ranger ranger, String message) {
        if (assignmentService.isHandlingAnEvent(ranger)) {
            throw new ConflictException(message);
        }
    }

    private RangerMeDto toMe(Ranger ranger) {
        Optional<EventAssignment> open = assignmentService.findOpenFor(ranger);
        RangerTaskDto pending = open.filter(assignment -> assignment.getStatus() == AssignmentStatus.PENDING).map(this::toTask).orElse(null);
        RangerTaskDto active = open.filter(assignment -> assignment.getStatus() == AssignmentStatus.ACCEPTED).map(this::toTask).orElse(null);
        Reserve reserve = ranger.getReserve();
        return new RangerMeDto(
                ranger.getId(),
                ranger.getFullName(),
                reserve.getId(),
                reserve.getDisplayName() == null ? reserve.getName() : reserve.getDisplayName(),
                ranger.getStatus(),
                ranger.getStatus().isOnShift(),
                ranger.getStatusUpdatedAt(),
                pending,
                active,
                notificationService.countMyUnread(ranger.getUser())
        );
    }

    private RangerTaskDto toTask(EventAssignment assignment) {
        Event event = assignment.getEvent();
        Reserve reserve = event.getReserve();
        List<String> photos = event.getMedia().stream()
                .filter(media -> "IMAGE".equals(media.getMediaType()))
                .map(media -> media.getMediaUrl())
                .toList();
        boolean isPending = assignment.getStatus() == AssignmentStatus.PENDING;
        return new RangerTaskDto(
                assignment.getId(),
                assignment.getStatus(),
                assignment.getInstructions(),
                assignment.getResponseNote(),
                assignment.getAssignedBy() == null ? null : assignment.getAssignedBy().getName(),
                assignment.getOfferedAt(),
                isPending ? assignment.getOfferedAt().plus(offerTimeoutMinutes, ChronoUnit.MINUTES) : null,
                assignment.getRespondedAt(),
                assignment.getFinishedAt(),
                event.getId(),
                event.getType(),
                event.getType().label(),
                event.getPriority(),
                event.getStatus(),
                event.getOrigin(),
                event.getDescription(),
                event.getReporterName(),
                event.getLatitude(),
                event.getLongitude(),
                reserve.getDisplayName() == null ? reserve.getName() : reserve.getDisplayName(),
                event.getCreatedAt(),
                photos
        );
    }
}
