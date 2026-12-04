package com.reserve.mobile;

import com.google.android.gms.maps.model.LatLng;

import java.util.Collections;
import java.util.List;

// An assignment as the ranger sees it: the offer or the work in progress, with the event's details
final class RangerTask {

    private final long assignmentId;
    private final String status;
    private final String instructions;
    private final String assignedByName;
    private final String offeredAt;
    private final String expiresAt;
    private final long eventId;
    private final String type;
    private final String typeLabel;
    private final String priority;
    private final String description;
    private final String reporterName;
    private final double latitude;
    private final double longitude;
    private final String reserveName;
    private final List<String> photoUrls;

    RangerTask(long assignmentId, String status, String instructions, String assignedByName, String offeredAt,
               String expiresAt, long eventId, String type, String typeLabel, String priority, String description,
               String reporterName, double latitude, double longitude, String reserveName, List<String> photoUrls) {
        this.assignmentId = assignmentId;
        this.status = status;
        this.instructions = instructions;
        this.assignedByName = assignedByName;
        this.offeredAt = offeredAt;
        this.expiresAt = expiresAt;
        this.eventId = eventId;
        this.type = type;
        this.typeLabel = typeLabel;
        this.priority = priority;
        this.description = description;
        this.reporterName = reporterName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.reserveName = reserveName;
        this.photoUrls = Collections.unmodifiableList(photoUrls);
    }

    // Getters
    long getAssignmentId() { return assignmentId; }
    String getStatus() { return status; }
    String getInstructions() { return instructions; }
    String getAssignedByName() { return assignedByName; }
    String getOfferedAt() { return offeredAt; }
    String getExpiresAt() { return expiresAt; }
    long getEventId() { return eventId; }
    String getType() { return type; }
    String getTypeLabel() { return typeLabel; }
    String getPriority() { return priority; }
    String getDescription() { return description; }
    String getReporterName() { return reporterName; }
    String getReserveName() { return reserveName; }
    List<String> getPhotoUrls() { return photoUrls; }

    boolean hasLocation() {
        return !Double.isNaN(latitude) && !Double.isNaN(longitude);
    }

    LatLng latLng() {
        return new LatLng(latitude, longitude);
    }
}
