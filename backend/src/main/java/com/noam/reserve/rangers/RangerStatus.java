package com.noam.reserve.rangers;

public enum RangerStatus {
    AVAILABLE("available"),
    BUSY("busy"),
    ON_ASSIGNMENT("on a report"),
    OFF_DUTY("off duty");

    private final String label;

    RangerStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    // on shift means the ranger can be reached for work, even if busy right now
    public boolean isOnShift() {
        return this != OFF_DUTY;
    }
}
