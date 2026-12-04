package com.reserve.mobile;

// One entry in the ranger's inbox; the server writes the text, so new kinds need no app update
final class RangerNotification {

    static final String ASSIGNMENT_OFFERED = "ASSIGNMENT_OFFERED";

    private final long id;
    private final String type;
    private final String title;
    private final String body;
    private final String createdAt;
    private final boolean read;

    RangerNotification(long id, String type, String title, String body, String createdAt, boolean read) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.body = body;
        this.createdAt = createdAt;
        this.read = read;
    }

    // Getters
    long getId() { return id; }
    String getType() { return type; }
    String getTitle() { return title; }
    String getBody() { return body; }
    String getCreatedAt() { return createdAt; }
    boolean isRead() { return read; }

    boolean isNewOffer() {
        return ASSIGNMENT_OFFERED.equals(type);
    }
}
