package com.noam.reserve.events.dto;

import java.time.Instant;

// One change in an event's audit trail
public record EventHistoryEntryDto(
        Long id,
        String action,
        String note,
        String performedByName,
        Instant createdAt
) {
}
