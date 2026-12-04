package com.noam.reserve.notifications;

import com.noam.reserve.assignments.EventAssignment;
import com.noam.reserve.events.Event;
import com.noam.reserve.notifications.dto.NotificationDto;
import com.noam.reserve.notifications.dto.NotificationInboxDto;
import com.noam.reserve.notifications.push.PushGateway;
import com.noam.reserve.notifications.push.PushMessage;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private static final int READ_RETENTION_DAYS = 30;

    private final NotificationRepository notificationRepository;
    private final PushGateway pushGateway;
    private final CurrentUserService currentUserService;

    public NotificationService(NotificationRepository notificationRepository, PushGateway pushGateway,
                               CurrentUserService currentUserService) {
        this.notificationRepository = notificationRepository;
        this.pushGateway = pushGateway;
        this.currentUserService = currentUserService;
    }

    // saved with the change that caused it; pushed only once that change is committed
    @Transactional
    public Notification notify(User recipient, NotificationType type, String title, String body,
                               Event event, EventAssignment assignment) {
        Notification notification = notificationRepository.save(new Notification(recipient, type, title, body, event, assignment));
        PushMessage message = new PushMessage(recipient.getId(), type.name(), title, body, pushData(event, assignment));
        afterCommit(() -> pushGateway.send(message));
        return notification;
    }

    @Transactional(readOnly = true)
    public NotificationInboxDto getMyInbox() {
        User user = currentUserService.getRequiredUser();
        List<NotificationDto> items = notificationRepository.findTop50ByRecipientIdOrderByCreatedAtDescIdDesc(user.getId()).stream()
                .map(this::toDto)
                .toList();
        return new NotificationInboxDto(notificationRepository.countByRecipientIdAndReadAtIsNull(user.getId()), items);
    }

    @Transactional(readOnly = true)
    public long countMyUnread(User user) {
        return notificationRepository.countByRecipientIdAndReadAtIsNull(user.getId());
    }

    @Transactional
    public NotificationInboxDto markMyNotificationsRead(List<Long> ids) {
        User user = currentUserService.getRequiredUser();
        if (ids == null || ids.isEmpty()) {
            notificationRepository.markAllRead(user.getId(), Instant.now());
        } else {
            notificationRepository.markRead(user.getId(), ids, Instant.now());
        }
        return getMyInbox();
    }

    // keeps the inbox small; unread items are never removed
    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public int deleteOldReadNotifications() {
        return notificationRepository.deleteReadBefore(Instant.now().minus(READ_RETENTION_DAYS, ChronoUnit.DAYS));
    }

    // Helper methods
    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private Map<String, String> pushData(Event event, EventAssignment assignment) {
        Map<String, String> data = new HashMap<>();
        if (event != null) {
            data.put("eventId", String.valueOf(event.getId()));
        }
        if (assignment != null) {
            data.put("assignmentId", String.valueOf(assignment.getId()));
        }
        return data;
    }

    private NotificationDto toDto(Notification notification) {
        return new NotificationDto(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getBody(),
                notification.getEvent() == null ? null : notification.getEvent().getId(),
                notification.getAssignment() == null ? null : notification.getAssignment().getId(),
                notification.getCreatedAt(),
                notification.getReadAt() != null
        );
    }
}
