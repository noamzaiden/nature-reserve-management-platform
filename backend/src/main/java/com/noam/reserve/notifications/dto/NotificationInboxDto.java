package com.noam.reserve.notifications.dto;

import java.util.List;

public record NotificationInboxDto(
        long unreadCount,
        List<NotificationDto> items
) {
}
