package com.noam.reserve.events;

public enum EventType {
    FIRE("Fire"),
    BLOCKAGE("Blocked trail"),
    FLOOD("Flooding"),
    ROCKFALL("Rockfall"),
    MEDICAL("Medical"),
    WILDLIFE("Dangerous animal"),
    DAMAGED_FACILITY("Damaged facility"),
    POLLUTION("Pollution"),
    VANDALISM("Vandalism"),
    OTHER("Other");

    private final String label;

    EventType(String label) {
        this.label = label;
    }

    // the name people see in notifications and messages
    public String label() {
        return label;
    }
}
