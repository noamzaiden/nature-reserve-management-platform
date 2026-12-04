package com.noam.reserve.reserves.dto;

public record ReserveSuggestionDto(
        Long id,
        String name,
        String displayName,
        String region
) {
}
