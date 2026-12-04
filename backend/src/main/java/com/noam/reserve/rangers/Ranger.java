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

import java.time.Instant;

// A field ranger of one reserve; rangers have no sign-in account yet
@Entity
@Table(name = "rangers")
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
        changeStatus(status);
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
    public Instant getCreatedAt() { return createdAt; }

    // keeps the time of the last real change, so "since 10:30" stays accurate
    public void changeStatus(RangerStatus newStatus) {
        if (newStatus == null || newStatus == status) {
            return;
        }
        status = newStatus;
        statusUpdatedAt = Instant.now();
    }
}
