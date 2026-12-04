package com.noam.reserve.rangers.dto;

// App access of a ranger, as the manager sees it
public record RangerAccountDto(
        String email,
        boolean enabled
) {
}
