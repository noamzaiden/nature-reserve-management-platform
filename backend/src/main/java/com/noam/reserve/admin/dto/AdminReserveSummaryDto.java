package com.noam.reserve.admin.dto;

import com.noam.reserve.reserves.dto.AreaDto;

import java.time.Instant;

public record AdminReserveSummaryDto(
        Long id,
        String name,
        String displayName,
        String region,
        AreaDto area,
        Long managerUserId,
        String managerName,
        String managerEmail,
        Double centerLatitude,
        Double centerLongitude,
        boolean active,
        long totalEvents,
        long openEvents,
        Instant createdAt
) {
}
