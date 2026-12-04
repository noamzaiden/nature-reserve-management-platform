package com.noam.reserve.events;

import com.noam.reserve.users.User;
import jakarta.persistence.*;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "event_logs")
@NoArgsConstructor
public class EventLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(length = 1000)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by_user_id")
    private User performedBy;

    // a copy of the name, kept even if the account is later removed
    @Column(name = "performed_by_name", length = 100)
    private String performedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public EventLog(Event event, String action, String note, User performedBy) {
        this.event = event;
        this.action = action;
        this.note = note;
        this.performedBy = performedBy;
        this.performedByName = performedBy == null ? null : performedBy.getName();
    }

    public Long getId() { return id; }
    public Event getEvent() { return event; }
    public String getAction() { return action; }
    public String getNote() { return note; }
    public User getPerformedBy() { return performedBy; }
    public String getPerformedByName() { return performedByName; }
    public Instant getCreatedAt() { return createdAt; }
}
