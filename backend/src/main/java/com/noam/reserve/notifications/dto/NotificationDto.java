package com.noam.reserve.notifications.dto;

import com.noam.reserve.notifications.NotificationType;

import java.time.Instant;

public record NotificationDto(
        Long id,
        NotificationType type,
        String title,
        String body,
        Long eventId,
        Long assignmentId,
        Instant createdAt,
        boolean read
) {
}
