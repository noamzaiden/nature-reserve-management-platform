package com.noam.reserve.reserves.dto;

import java.time.Instant;

public record ReservePoiResponseDto(
        Long id,
        Long reserveId,
        Long typeId,
        String typeName,
        String name,
        String description,
        Double latitude,
        Double longitude,
        Instant createdAt
) {
}
