package com.noam.reserve.events;

import com.noam.reserve.events.dto.TravelerFeedDto;
import com.noam.reserve.reserves.ReservePoiService;
import com.noam.reserve.reserves.ReserveService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Builds the single payload the traveler app polls
@Service
public class TravelerFeedService {

    private final ReserveService reserveService;
    private final EventService eventService;
    private final ReservePoiService reservePoiService;

    public TravelerFeedService(ReserveService reserveService, EventService eventService,
                               ReservePoiService reservePoiService) {
        this.reserveService = reserveService;
        this.eventService = eventService;
        this.reservePoiService = reservePoiService;
    }

    @Transactional(readOnly = true)
    public TravelerFeedDto getFeed() {
        return new TravelerFeedDto(
                reserveService.getPublicReserves(),
                eventService.getAllPublishedForTravelers(),
                eventService.getRecentlyResolvedForTravelers(),
                reservePoiService.getAllPublicPois()
        );
    }
}
