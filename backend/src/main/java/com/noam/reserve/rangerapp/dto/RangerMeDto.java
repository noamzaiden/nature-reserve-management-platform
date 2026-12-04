package com.noam.reserve.rangerapp.dto;

import com.noam.reserve.rangers.RangerStatus;

import java.time.Instant;

// Everything the ranger's app polls for; it holds no timestamps that change on every request, so ETags work
public record RangerMeDto(
        Long rangerId,
        String fullName,
        Long reserveId,
        String reserveName,
        RangerStatus status,
        boolean onShift,
        Instant statusUpdatedAt,
        RangerTaskDto pendingOffer,
        RangerTaskDto activeTask,
        long unreadNotifications
) {
}
