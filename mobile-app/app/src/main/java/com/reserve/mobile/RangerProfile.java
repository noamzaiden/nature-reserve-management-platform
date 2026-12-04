package com.reserve.mobile;

// The signed-in ranger's state, as returned by the backend on every sync
final class RangerProfile {

    static final String AVAILABLE = "AVAILABLE";
    static final String BUSY = "BUSY";
    static final String ON_ASSIGNMENT = "ON_ASSIGNMENT";
    static final String OFF_DUTY = "OFF_DUTY";

    private final long rangerId;
    private final String fullName;
    private final String reserveName;
    private final String status;
    private final boolean onShift;
    private final String statusUpdatedAt;
    private final RangerTask pendingOffer;
    private final RangerTask activeTask;
    private final int unreadNotifications;

    RangerProfile(long rangerId, String fullName, String reserveName, String status, boolean onShift,
                  String statusUpdatedAt, RangerTask pendingOffer, RangerTask activeTask, int unreadNotifications) {
        this.rangerId = rangerId;
        this.fullName = fullName;
        this.reserveName = reserveName;
        this.status = status;
        this.onShift = onShift;
        this.statusUpdatedAt = statusUpdatedAt;
        this.pendingOffer = pendingOffer;
        this.activeTask = activeTask;
        this.unreadNotifications = unreadNotifications;
    }

    // Getters
    long getRangerId() { return rangerId; }
    String getFullName() { return fullName; }
    String getReserveName() { return reserveName; }
    String getStatus() { return status; }
    boolean isOnShift() { return onShift; }
    String getStatusUpdatedAt() { return statusUpdatedAt; }
    RangerTask getPendingOffer() { return pendingOffer; }
    RangerTask getActiveTask() { return activeTask; }
    int getUnreadNotifications() { return unreadNotifications; }

    boolean isAvailable() {
        return AVAILABLE.equals(status);
    }

    boolean isOnAssignment() {
        return ON_ASSIGNMENT.equals(status);
    }
}
