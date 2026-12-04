package com.noam.reserve.rangers.dto;

import java.time.Instant;

// App access of a ranger, as the manager sees it
public record RangerAccountDto(
        String email,
        boolean enabled,
        Instant lastSeenAt
) {
}
