package com.reserve.mobile;

final class RangerNotification {

    private final long id;
    private final String title;
    private final String body;
    private final String createdAt;
    private final boolean read;

    RangerNotification(long id, String title, String body, String createdAt, boolean read) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.createdAt = createdAt;
        this.read = read;
    }

    // Getters
    long getId() { return id; }
    String getTitle() { return title; }
    String getBody() { return body; }
    String getCreatedAt() { return createdAt; }
    boolean isRead() { return read; }
}
