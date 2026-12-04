package com.noam.reserve.events.dto;

import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;

// What travelers may see about an event, without reporter or staff details
public record PublicEventDto(
        Long id,
        Long reserveId,
        EventType type,
        EventPriority priority,
        EventStatus status,
        String description,
        Double latitude,
        Double longitude,
        Instant createdAt,
        Instant updatedAt
) {
}
