package com.noam.reserve.assignments;

import com.noam.reserve.events.Event;
import com.noam.reserve.rangers.Ranger;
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
import jakarta.persistence.Table;

import java.time.Instant;

// One offer of an event to one ranger, from the offer until its outcome
@Entity
@Table(name = "event_assignments")
public class EventAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ranger_id", nullable = false)
    private Ranger ranger;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentStatus status = AssignmentStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_user_id")
    private User assignedBy;

    @Column(length = 500)
    private String instructions;

    // the decline or hand-back reason, or the completion note
    @Column(name = "response_note", length = 500)
    private String responseNote;

    @Column(name = "offered_at", nullable = false)
    private Instant offeredAt = Instant.now();

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected EventAssignment() {
    }

    public EventAssignment(Event event, Ranger ranger, User assignedBy, String instructions) {
        this.event = event;
        this.ranger = ranger;
        this.assignedBy = assignedBy;
        this.instructions = instructions;
    }

    // Getters
    public Long getId() { return id; }
    public Event getEvent() { return event; }
    public Ranger getRanger() { return ranger; }
    public AssignmentStatus getStatus() { return status; }
    public User getAssignedBy() { return assignedBy; }
    public String getInstructions() { return instructions; }
    public String getResponseNote() { return responseNote; }
    public Instant getOfferedAt() { return offeredAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public Instant getFinishedAt() { return finishedAt; }

    public boolean isOpen() {
        return status.isOpen();
    }

    // State changes; the service checks who may make them
    void accept() {
        status = AssignmentStatus.ACCEPTED;
        respondedAt = Instant.now();
    }

    void finish(AssignmentStatus outcome, String note) {
        if (status == AssignmentStatus.PENDING) {
            respondedAt = Instant.now();
        }
        status = outcome;
        responseNote = note;
        finishedAt = Instant.now();
    }
}
