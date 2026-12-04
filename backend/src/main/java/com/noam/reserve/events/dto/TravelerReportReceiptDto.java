package com.noam.reserve.events.dto;

import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;

// Returned once when a traveler sends a report; the token is the only way to look the report up again
public record TravelerReportReceiptDto(
        Long id,
        String trackingToken,
        EventType type,
        EventStatus status,
        Instant createdAt
) {
}
