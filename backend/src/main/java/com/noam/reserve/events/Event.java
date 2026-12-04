package com.noam.reserve.events;

import com.noam.reserve.assignments.EventAssignment;
import com.noam.reserve.reserves.Reserve;
import jakarta.persistence.*;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.util.ArrayList;
import java.util.List;
import java.time.Instant;

@Entity
@Table(name = "events")
@NoArgsConstructor
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserve_id", nullable = false)
    private Reserve reserve;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventOrigin origin = EventOrigin.MANAGER;

    @Column(length = 1000)
    private String description;

    @Column(name = "reporter_name", length = 120)
    private String reporterName;

    @Column(name = "published_to_travelers", nullable = false)
    private boolean publishedToTravelers;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    // the open assignment, or the completed one that shows who handled a closed event
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_assignment_id")
    private EventAssignment currentAssignment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    // lets the traveler who sent the report check its status
    @Column(name = "tracking_token", length = 64)
    private String trackingToken;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EventMedia> media = new ArrayList<>();

    public Event(Reserve reserve, EventPriority priority, EventStatus status, EventType type, String description,
                 Double latitude, Double longitude) {
        this.reserve = reserve;
        this.priority = priority;
        this.status = status;
        this.type = type;
        this.description = description;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Reserve getReserve() { return reserve; }
    public void setReserve(Reserve reserve) { this.reserve = reserve; }
    public EventPriority getPriority() { return priority; }
    public void setPriority(EventPriority priority) { this.priority = priority; }
    public EventStatus getStatus() { return status; }
    public void setStatus(EventStatus status) { this.status = status; }
    public EventType getType() { return type; }
    public void setType(EventType type) { this.type = type; }
    public EventOrigin getOrigin() { return origin; }
    public void setOrigin(EventOrigin origin) { this.origin = origin; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getReporterName() { return reporterName; }
    public void setReporterName(String reporterName) { this.reporterName = reporterName; }
    public boolean isPublishedToTravelers() { return publishedToTravelers; }
    public void setPublishedToTravelers(boolean publishedToTravelers) { this.publishedToTravelers = publishedToTravelers; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public EventAssignment getCurrentAssignment() { return currentAssignment; }
    public void setCurrentAssignment(EventAssignment currentAssignment) { this.currentAssignment = currentAssignment; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getClosedAt() { return closedAt; }
    public String getTrackingToken() { return trackingToken; }
    public void setTrackingToken(String trackingToken) { this.trackingToken = trackingToken; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public List<EventMedia> getMedia() { return media; }
    public void setMedia(List<EventMedia> media) { this.media = media; }

    public void addMedia(EventMedia mediaItem) {
        media.add(mediaItem);
        mediaItem.setEvent(this);
    }

    @Override
    public String toString() {
        return "Event{" +
                "id=" + id +
                ", priority=" + priority +
                ", status=" + status +
                ", type=" + type +
                ", origin=" + origin +
                ", publishedToTravelers=" + publishedToTravelers +
                ", latitude=" + latitude +
                ", longitude=" + longitude +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                ", closedAt=" + closedAt +
                '}';
    }
}
