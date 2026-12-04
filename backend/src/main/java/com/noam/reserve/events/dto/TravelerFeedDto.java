package com.noam.reserve.events.dto;

import com.noam.reserve.reserves.dto.ReservePoiResponseDto;
import com.noam.reserve.reserves.dto.ReserveResponseDto;

import java.util.List;

// Everything the traveler app shows, so one request refreshes the whole app
public record TravelerFeedDto(
        List<ReserveResponseDto> reserves,
        List<PublicEventDto> events,
        List<PublicEventDto> resolvedEvents,
        List<ReservePoiResponseDto> pois
) {
}
