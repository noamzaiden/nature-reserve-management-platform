package com.reserve.mobile;

import com.google.android.gms.maps.model.LatLng;

public final class Event {

    private final long id;
    private final long reserveId;
    private final String type;
    private final String priority;
    private final String description;
    private final double latitude;
    private final double longitude;
    private final String status;
    private final String createdAt;
    private final String updatedAt;

    public Event(long id, long reserveId, String type, String priority, String description,
                 double latitude, double longitude, String status, String createdAt, String updatedAt) {
        this.id = id;
        this.reserveId = reserveId;
        this.type = type;
        this.priority = priority;
        this.description = description == null ? "" : description;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status == null ? "" : status;
        this.createdAt = createdAt == null ? "" : createdAt;
        this.updatedAt = updatedAt == null || updatedAt.isEmpty() ? this.createdAt : updatedAt;
    }

    public long getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    // when the status last changed, so "handled 10 min ago" reads right
    public String getUpdatedAt() {
        return updatedAt;
    }

    public long getReserveId() {
        return reserveId;
    }

    public String getType() {
        return type;
    }

    public String getPriority() {
        return priority;
    }

    public String getDescription() {
        return description;
    }

    public boolean isFire() {
        return type != null && "FIRE".equalsIgnoreCase(type.trim());
    }

    public boolean hasCoordinates() {
        return !Double.isNaN(latitude) && !Double.isNaN(longitude);
    }

    public LatLng latLng() {
        return new LatLng(latitude, longitude);
    }
}
