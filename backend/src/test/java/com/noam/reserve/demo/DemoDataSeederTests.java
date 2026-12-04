package com.noam.reserve.demo;

import com.noam.reserve.auth.AuthService;
import com.noam.reserve.auth.dto.LoginRequestDto;
import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventRepository;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.TravelerFeedService;
import com.noam.reserve.events.dto.TravelerFeedDto;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "app.demo-data.enabled=true")
class DemoDataSeederTests {

    @Autowired
    private DemoDataSeeder demoDataSeeder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private TravelerFeedService travelerFeedService;

    @Autowired
    private RangerRepository rangerRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private AuthService authService;

    @Test
    @Transactional
    void demoManagersOwnTheirReserves() {
        User maya = userRepository.findByEmailIgnoreCase("maya.levi@reserve.local").orElseThrow();
        Reserve carmel = reserveRepository.findByNameIgnoreCase("Mount Carmel Nature Reserve").orElseThrow();

        assertEquals(maya.getId(), carmel.getManager().getId());
    }

    @Test
    @Transactional
    void travelersSeePublishedDemoEventsAndPlaces() {
        TravelerFeedDto feed = travelerFeedService.getFeed();

        assertFalse(feed.events().isEmpty());
        assertTrue(feed.pois().stream().anyMatch(poi -> poi.name().equals("Nahal David entrance")));
    }

    @Test
    @Transactional
    void demoRangersWorkInTheirReservesAndOneHandlesTheFire() {
        Reserve carmel = reserveRepository.findByNameIgnoreCase("Mount Carmel Nature Reserve").orElseThrow();
        Event fire = eventRepository.findByReserveId(carmel.getId()).stream()
                .filter(event -> event.getType() == EventType.FIRE)
                .findFirst()
                .orElseThrow();

        assertEquals(4, rangerRepository.findByReserveIdInOrderByFullNameAsc(List.of(carmel.getId())).size());
        assertEquals("Yossi Mizrahi", fire.getCurrentAssignment().getRanger().getFullName());
    }

    @Test
    void demoRangersCanSignInToTheApp() {
        LoginRequestDto request = new LoginRequestDto();
        request.setEmail("dana.peretz@reserve.local");
        request.setPassword("ReserveDemo2026!");

        assertEquals("RANGER", authService.login(request).role());
    }

    @Test
    void loadingTwiceDoesNotDuplicateData() throws Exception {
        long usersBefore = userRepository.count();
        long rangersBefore = rangerRepository.count();
        ApplicationArguments args = new DefaultApplicationArguments();

        demoDataSeeder.run(args);

        assertEquals(usersBefore, userRepository.count());
        assertEquals(rangersBefore, rangerRepository.count());
    }
}
