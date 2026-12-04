package com.noam.reserve.assignments;

// Published after every assignment change; notifications and future channels listen to it
public record AssignmentChangedEvent(
        Long assignmentId,
        Long eventId,
        Long rangerId,
        AssignmentStatus previousStatus,
        AssignmentStatus newStatus,
        Long actorUserId
) {
}
