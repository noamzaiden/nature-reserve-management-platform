package com.noam.reserve.admin.dto;

import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.reserves.dto.AreaDto;

import java.time.LocalDateTime;
import java.util.List;

public record AdminReserveDetailDto(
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
        LocalDateTime createdAt,
        List<EventResponseDto> events
) {
}
