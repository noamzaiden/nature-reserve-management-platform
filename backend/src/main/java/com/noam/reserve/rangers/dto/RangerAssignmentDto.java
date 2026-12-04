package com.noam.reserve.rangers.dto;

import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;

// An open event a ranger is handling
public record RangerAssignmentDto(
        Long eventId,
        EventType type,
        EventPriority priority,
        EventStatus status,
        String description,
        Instant createdAt
) {
}
