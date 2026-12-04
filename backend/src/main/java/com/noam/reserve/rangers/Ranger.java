package com.noam.reserve.rangers;

import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.users.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;

// A field ranger of one reserve; rangers have no sign-in account yet
// only changed columns are written, so presence updates and status changes never overwrite each other
@Entity
@Table(name = "rangers")
@DynamicUpdate
public class Ranger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserve_id", nullable = false)
    private Reserve reserve;

    // the ranger's sign-in for the mobile app, created by their manager
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RangerStatus status = RangerStatus.AVAILABLE;

    @Column(name = "status_updated_at", nullable = false)
    private Instant statusUpdatedAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "status_changed_by", nullable = false, length = 20)
    private StatusSource statusChangedBy = StatusSource.MANAGER;

    // when the ranger's app last reached the server
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Ranger() {
    }

    public Ranger(Reserve reserve, String fullName, String phone, String notes, RangerStatus status) {
        this.reserve = reserve;
        this.fullName = fullName;
        this.phone = phone;
        this.notes = notes;
        changeStatus(status, StatusSource.MANAGER);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public Reserve getReserve() { return reserve; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public boolean hasAppAccount() { return user != null; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public RangerStatus getStatus() { return status; }
    public Instant getStatusUpdatedAt() { return statusUpdatedAt; }
    public StatusSource getStatusChangedBy() { return statusChangedBy; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getCreatedAt() { return createdAt; }

    // use RangerStatusService, which also writes the status log; returns false when nothing changed
    boolean changeStatus(RangerStatus newStatus, StatusSource source) {
        if (newStatus == null || newStatus == status) {
            return false;
        }
        status = newStatus;
        statusChangedBy = source;
        statusUpdatedAt = Instant.now();
        return true;
    }
}
