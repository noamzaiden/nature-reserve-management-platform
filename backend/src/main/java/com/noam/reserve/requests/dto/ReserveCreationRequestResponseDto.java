package com.noam.reserve.requests.dto;

import java.time.Instant;

public record ReserveCreationRequestResponseDto(
        Long id,
        String reserveName,
        String message,
        String status,
        Long requestedByUserId,
        String requestedByName,
        String requestedByEmail,
        Instant createdAt,
        Instant resolvedAt
) {
}
