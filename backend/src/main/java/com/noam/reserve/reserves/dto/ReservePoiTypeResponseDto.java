package com.noam.reserve.reserves.dto;

import java.time.Instant;

public record ReservePoiTypeResponseDto(
        Long id,
        Long reserveId,
        String name,
        boolean systemDefault,
        Instant createdAt
) {
}
