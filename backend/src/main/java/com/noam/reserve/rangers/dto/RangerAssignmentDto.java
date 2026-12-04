package com.noam.reserve.rangers.dto;

import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;

// An open assignment of a ranger: waiting for an answer or being handled
public record RangerAssignmentDto(
        Long assignmentId,
        AssignmentStatus assignmentStatus,
        Long eventId,
        EventType type,
        EventPriority priority,
        EventStatus status,
        String description,
        Instant offeredAt
) {
}
