package com.noam.reserve.demo;

import com.noam.reserve.events.TravelerFeedService;
import com.noam.reserve.events.dto.TravelerFeedDto;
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
    void loadingTwiceDoesNotDuplicateData() throws Exception {
        long usersBefore = userRepository.count();
        ApplicationArguments args = new DefaultApplicationArguments();

        demoDataSeeder.run(args);

        assertEquals(usersBefore, userRepository.count());
    }
}
