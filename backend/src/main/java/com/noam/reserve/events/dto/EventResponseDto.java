package com.noam.reserve.events.dto;

import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.EventOrigin;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Getter
@Setter
public class EventResponseDto {
    private Long id;
    private Long reserveId;
    private String reserveName;
    private EventPriority priority;
    private EventStatus status;
    private EventType type;
    private EventOrigin origin;
    private String description;
    private String reporterName;
    private boolean publishedToTravelers;
    private Double latitude;
    private Double longitude;
    private Long assignedRangerId;
    private String assignedRangerName;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant closedAt;
    private List<EventMediaDto> media;

    public EventResponseDto() {
    }

    public EventResponseDto(Long id, Long reserveId, String reserveName, EventPriority priority, EventStatus status, EventType type,
                            EventOrigin origin, String description, String reporterName, boolean publishedToTravelers,
                            Double latitude, Double longitude, Long assignedRangerId, String assignedRangerName,
                            Instant createdAt, Instant updatedAt, Instant closedAt,
                            List<EventMediaDto> media) {
        this.id = id;
        this.reserveId = reserveId;
        this.reserveName = reserveName;
        this.priority = priority;
        this.status = status;
        this.type = type;
        this.origin = origin;
        this.description = description;
        this.reporterName = reporterName;
        this.publishedToTravelers = publishedToTravelers;
        this.latitude = latitude;
        this.longitude = longitude;
        this.assignedRangerId = assignedRangerId;
        this.assignedRangerName = assignedRangerName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.closedAt = closedAt;
        this.media = media;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EventResponseDto that = (EventResponseDto) o;
        return Objects.equals(id, that.id)
                && Objects.equals(reserveId, that.reserveId)
                && Objects.equals(reserveName, that.reserveName)
                && priority == that.priority
                && status == that.status
                && type == that.type
                && origin == that.origin
                && Objects.equals(description, that.description)
                && Objects.equals(reporterName, that.reporterName)
                && publishedToTravelers == that.publishedToTravelers
                && Objects.equals(latitude, that.latitude)
                && Objects.equals(longitude, that.longitude)
                && Objects.equals(assignedRangerId, that.assignedRangerId)
                && Objects.equals(assignedRangerName, that.assignedRangerName)
                && Objects.equals(createdAt, that.createdAt)
                && Objects.equals(updatedAt, that.updatedAt)
                && Objects.equals(closedAt, that.closedAt)
                && Objects.equals(media, that.media);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, reserveId, reserveName, priority, status, type, origin, description, reporterName,
                publishedToTravelers, latitude, longitude, assignedRangerId, assignedRangerName, createdAt, updatedAt, closedAt, media);
    }

    @Override
    public String toString() {
        return "EventResponseDto{" +
                "id=" + id +
                ", reserveId=" + reserveId +
                ", reserveName='" + reserveName + '\'' +
                ", priority=" + priority +
                ", status=" + status +
                ", type=" + type +
                ", origin=" + origin +
                ", description='" + description + '\'' +
                ", reporterName='" + reporterName + '\'' +
                ", publishedToTravelers=" + publishedToTravelers +
                ", latitude=" + latitude +
                ", longitude=" + longitude +
                ", assignedRangerId=" + assignedRangerId +
                ", assignedRangerName='" + assignedRangerName + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                ", closedAt=" + closedAt +
                ", media=" + media +
                '}';
    }
}
