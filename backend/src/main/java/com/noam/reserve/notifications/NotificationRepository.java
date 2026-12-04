package com.noam.reserve.notifications;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByRecipientIdOrderByCreatedAtDescIdDesc(Long recipientId);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    // cleared afterwards, so a following read of the inbox sees the new state
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :readAt where n.recipient.id = :recipientId and n.readAt is null")
    int markAllRead(@Param("recipientId") Long recipientId, @Param("readAt") Instant readAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :readAt where n.recipient.id = :recipientId and n.id in :ids and n.readAt is null")
    int markRead(@Param("recipientId") Long recipientId, @Param("ids") Collection<Long> ids, @Param("readAt") Instant readAt);

    @Modifying
    @Query("delete from Notification n where n.readAt is not null and n.createdAt < :cutoff")
    int deleteReadBefore(@Param("cutoff") Instant cutoff);
}
