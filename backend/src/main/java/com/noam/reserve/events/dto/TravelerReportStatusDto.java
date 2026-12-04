package com.noam.reserve.events.dto;

import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;

// The progress of a traveler's own report: received, being handled, or handled. Nothing about who handles it.
public record TravelerReportStatusDto(
        Long id,
        EventType type,
        EventStatus status,
        Instant updatedAt
) {
}
