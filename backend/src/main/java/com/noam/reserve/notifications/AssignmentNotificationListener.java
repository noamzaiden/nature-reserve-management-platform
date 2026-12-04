package com.noam.reserve.notifications;

import com.noam.reserve.assignments.AssignmentChangedEvent;
import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.assignments.EventAssignment;
import com.noam.reserve.assignments.EventAssignmentRepository;
import com.noam.reserve.events.Event;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.users.User;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;


// Tells the other side about every assignment change: the ranger hears what the manager did, and the other way round
@Component
public class AssignmentNotificationListener {

    private final EventAssignmentRepository assignmentRepository;
    private final NotificationService notificationService;

    public AssignmentNotificationListener(EventAssignmentRepository assignmentRepository,
                                          NotificationService notificationService) {
        this.assignmentRepository = assignmentRepository;
        this.notificationService = notificationService;
    }

    @EventListener
    public void onAssignmentChanged(AssignmentChangedEvent change) {
        EventAssignment assignment = assignmentRepository.findWithDetailsById(change.assignmentId()).orElse(null);
        if (assignment == null) {
            return;
        }
        Event event = assignment.getEvent();
        Ranger ranger = assignment.getRanger();
        User rangerAccount = ranger.getUser();
        User manager = event.getReserve().getManager();
        Long actorId = change.actorUserId();
        String what = event.getType().label();
        String where = event.getReserve().getDisplayName() == null ? event.getReserve().getName() : event.getReserve().getDisplayName();

        boolean actorIsRanger = rangerAccount != null && rangerAccount.getId().equals(actorId);
        User otherSide = actorIsRanger ? manager : rangerAccount;
        if (actorId == null) {
            // changes made by the system, like an expired offer, concern both sides
            notifyBoth(assignment, change.newStatus(), what, where);
            return;
        }
        if (otherSide == null || otherSide.getId().equals(actorId)) {
            return;
        }

        switch (change.newStatus()) {
            case PENDING -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_OFFERED,
                    "New assignment: " + what,
                    joinLines(where, firstNonBlank(assignment.getInstructions(), event.getDescription())), event, assignment);
            case ACCEPTED -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_ACCEPTED,
                    ranger.getFullName() + " accepted: " + what, where, event, assignment);
            case DECLINED -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_DECLINED,
                    actorIsRanger ? ranger.getFullName() + " declined: " + what : "Assignment withdrawn: " + what,
                    assignment.getResponseNote(), event, assignment);
            case COMPLETED -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_COMPLETED,
                    actorIsRanger ? ranger.getFullName() + " finished: " + what : what + " was closed",
                    assignment.getResponseNote(), event, assignment);
            case RELEASED -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_RELEASED,
                    ranger.getFullName() + " handed back: " + what, assignment.getResponseNote(), event, assignment);
            case CANCELLED -> notificationService.notify(otherSide, NotificationType.ASSIGNMENT_CANCELLED,
                    "Assignment withdrawn: " + what, firstNonBlank(assignment.getResponseNote(), where), event, assignment);
            default -> {
            }
        }
    }

    // Helper methods
    private void notifyBoth(EventAssignment assignment, AssignmentStatus status, String what, String where) {
        if (status != AssignmentStatus.EXPIRED) {
            return;
        }
        Event event = assignment.getEvent();
        User manager = event.getReserve().getManager();
        User rangerAccount = assignment.getRanger().getUser();
        if (manager != null) {
            notificationService.notify(manager, NotificationType.ASSIGNMENT_EXPIRED,
                    "No answer from " + assignment.getRanger().getFullName() + ": " + what,
                    "The offer expired. Send another ranger.", event, assignment);
        }
        if (rangerAccount != null) {
            notificationService.notify(rangerAccount, NotificationType.ASSIGNMENT_EXPIRED,
                    "Assignment expired: " + what, where, event, assignment);
        }
    }

    private String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }

    private String joinLines(String first, String second) {
        return second == null || second.isBlank() ? first : first + " · " + second;
    }
}
