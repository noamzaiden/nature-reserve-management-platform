package com.noam.reserve.assignments;

import java.util.EnumSet;
import java.util.Set;

public enum AssignmentStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED,
    CANCELLED,
    RELEASED,
    COMPLETED;

    // an open assignment still holds the event and the ranger
    public static final Set<AssignmentStatus> OPEN = EnumSet.of(PENDING, ACCEPTED);

    public boolean isOpen() {
        return OPEN.contains(this);
    }
}
