package com.noam.reserve.notifications.push;

import java.util.Map;

// What a push channel needs to show a notification on a device
public record PushMessage(
        Long recipientUserId,
        String type,
        String title,
        String body,
        Map<String, String> data
) {
}
