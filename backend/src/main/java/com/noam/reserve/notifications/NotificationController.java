package com.noam.reserve.notifications;

import com.noam.reserve.notifications.dto.MarkNotificationsReadDto;
import com.noam.reserve.notifications.dto.NotificationInboxDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The signed-in user's own inbox, for managers and rangers alike
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public NotificationInboxDto getInbox() {
        return notificationService.getMyInbox();
    }

    @PostMapping("/read")
    public NotificationInboxDto markRead(@RequestBody(required = false) MarkNotificationsReadDto request) {
        return notificationService.markMyNotificationsRead(request == null ? null : request.getIds());
    }
}
