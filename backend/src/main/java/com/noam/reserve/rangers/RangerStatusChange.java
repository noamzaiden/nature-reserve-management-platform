package com.noam.reserve.rangers;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

// One row per status change, kept for shift reports
@Entity
@Table(name = "ranger_status_log")
public class RangerStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ranger_id", nullable = false)
    private Long rangerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private RangerStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    private RangerStatus toStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "changed_by", nullable = false, length = 20)
    private StatusSource changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    protected RangerStatusChange() {
    }

    public RangerStatusChange(Long rangerId, RangerStatus fromStatus, RangerStatus toStatus, StatusSource changedBy) {
        this.rangerId = rangerId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
    }

    // Getters
    public Long getId() { return id; }
    public Long getRangerId() { return rangerId; }
    public RangerStatus getFromStatus() { return fromStatus; }
    public RangerStatus getToStatus() { return toStatus; }
    public StatusSource getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
}
