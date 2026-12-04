package com.noam.reserve;

import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventRepository;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.TravelerFeedService;
import com.noam.reserve.events.dto.PublicEventDto;
import com.noam.reserve.events.dto.TravelerFeedDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReservePoi;
import com.noam.reserve.reserves.ReservePoiRepository;
import com.noam.reserve.reserves.ReservePoiType;
import com.noam.reserve.reserves.ReservePoiTypeRepository;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TravelerFeedTests extends AbstractHttpTest {

    @Autowired
    private TravelerFeedService travelerFeedService;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private ReservePoiTypeRepository reservePoiTypeRepository;

    @Autowired
    private ReservePoiRepository reservePoiRepository;

    @Test
    void unchangedFeedReturnsNotModified() throws Exception {
        HttpResponse<String> first = get("/api/public/feed");
        String etag = first.headers().firstValue("ETag").orElseThrow();

        HttpResponse<String> second = get("/api/public/feed", "If-None-Match", etag);

        assertEquals(200, first.statusCode());
        assertEquals(304, second.statusCode());
        assertTrue(second.body().isEmpty());
    }

    @Test
    void feedDoesNotExposeReporterNames() throws Exception {
        HttpResponse<String> response = get("/api/public/feed");

        assertEquals(200, response.statusCode());
        assertFalse(response.body().contains("reporterName"));
        assertFalse(response.body().contains("assignment"));
    }

    @Test
    @Transactional
    void feedOnlyIncludesPublishedOpenEventsOfActiveReserves() {
        List<Reserve> unassigned = reserveRepository.findByManagerIsNullOrderByNameAsc();
        Reserve activeReserve = unassigned.get(0);
        Reserve inactiveReserve = unassigned.get(1);
        activeReserve.setManager(createManager());

        Event published = saveEvent(activeReserve, EventStatus.OPEN, true);
        Event hidden = saveEvent(activeReserve, EventStatus.OPEN, false);
        Event closed = saveEvent(activeReserve, EventStatus.CLOSED, true);
        Event onInactiveReserve = saveEvent(inactiveReserve, EventStatus.OPEN, true);

        ReservePoiType waterType = reservePoiTypeRepository.save(new ReservePoiType(activeReserve, "Water Point", true));
        reservePoiRepository.save(new ReservePoi(activeReserve, waterType, "Spring", null,
                activeReserve.getCenterLatitude(), activeReserve.getCenterLongitude()));

        TravelerFeedDto feed = travelerFeedService.getFeed();
        List<Long> eventIds = feed.events().stream().map(PublicEventDto::id).toList();

        assertTrue(eventIds.contains(published.getId()));
        assertFalse(eventIds.contains(hidden.getId()));
        assertFalse(eventIds.contains(closed.getId()));
        assertFalse(eventIds.contains(onInactiveReserve.getId()));
        assertTrue(feed.reserves().stream().anyMatch(reserve -> reserve.getId().equals(activeReserve.getId())));
        assertFalse(feed.reserves().stream().anyMatch(reserve -> reserve.getId().equals(inactiveReserve.getId())));
        assertTrue(feed.pois().stream().anyMatch(poi -> poi.name().equals("Spring") && poi.typeName().equals("Water Point")));
    }

    @Test
    @Transactional
    void handledEventsStayVisibleForADay() {
        Reserve activeReserve = reserveRepository.findByManagerIsNullOrderByNameAsc().get(0);
        activeReserve.setManager(createManager());
        Event handledToday = saveEvent(activeReserve, EventStatus.CLOSED, true);
        handledToday.setClosedAt(Instant.now().minus(2, ChronoUnit.HOURS));
        Event handledLastWeek = saveEvent(activeReserve, EventStatus.CLOSED, true);
        handledLastWeek.setClosedAt(Instant.now().minus(7, ChronoUnit.DAYS));
        eventRepository.flush();

        List<Long> resolvedIds = travelerFeedService.getFeed().resolvedEvents().stream().map(PublicEventDto::id).toList();

        assertTrue(resolvedIds.contains(handledToday.getId()));
        assertFalse(resolvedIds.contains(handledLastWeek.getId()));
    }

    // Helper methods
    private User createManager() {
        User manager = new User();
        manager.setName("Feed Manager");
        manager.setEmail("feed.manager@example.com");
        manager.setPasswordHash("not-used");
        manager.setRole(UserRole.MANAGER);
        return userRepository.save(manager);
    }

    private Event saveEvent(Reserve reserve, EventStatus status, boolean published) {
        Event event = new Event(reserve, EventPriority.HIGH, status, EventType.FIRE, "Smoke near the trail",
                reserve.getCenterLatitude(), reserve.getCenterLongitude());
        event.setPublishedToTravelers(published);
        return eventRepository.save(event);
    }
}
