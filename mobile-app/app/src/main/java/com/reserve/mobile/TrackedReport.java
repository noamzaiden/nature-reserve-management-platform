package com.reserve.mobile;

// A report this device sent; the token from the receipt is the only way to look it up again
final class TrackedReport {

    static final String CLOSED = "CLOSED";

    private final long id;
    private final String token;
    private final String type;
    private final String status;
    private final String sentAt;
    private final String updatedAt;

    TrackedReport(long id, String token, String type, String status, String sentAt, String updatedAt) {
        this.id = id;
        this.token = token;
        this.type = type;
        this.status = status;
        this.sentAt = sentAt;
        this.updatedAt = updatedAt;
    }

    // Getters
    long getId() { return id; }
    String getToken() { return token; }
    String getType() { return type; }
    String getStatus() { return status; }
    String getSentAt() { return sentAt; }
    String getUpdatedAt() { return updatedAt; }

    boolean isHandled() {
        return CLOSED.equals(status);
    }

    TrackedReport withStatus(String newStatus, String newUpdatedAt) {
        return new TrackedReport(id, token, type, newStatus, sentAt, newUpdatedAt);
    }
}
