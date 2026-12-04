package com.noam.reserve.events;

import com.noam.reserve.events.dto.EventHistoryEntryDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.events.dto.EventUpdateRequestDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.UserPrincipal;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class EventWorkflowTests {

    @Autowired
    private EventService eventService;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    private Reserve reserve;
    private User manager;

    @BeforeEach
    void setUp() {
        manager = saveManager("workflow.manager@example.com");
        reserve = reserveRepository.findByManagerIsNullOrderByNameAsc().get(0);
        reserve.setManager(manager);
        signInAs(manager);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void historyListsReadableChangesNewestFirst() {
        EventResponseDto event = createEvent();

        eventService.updateStatus(event.getId(), EventStatus.IN_PROGRESS);
        eventService.updatePriority(event.getId(), EventPriority.HIGH);
        List<EventHistoryEntryDto> history = eventService.getHistory(event.getId());

        assertEquals(3, history.size());
        assertEquals("PRIORITY_UPDATED", history.get(0).action());
        assertEquals("MEDIUM to HIGH", history.get(0).note());
        assertEquals("OPEN to IN_PROGRESS", history.get(1).note());
        assertEquals(manager.getName(), history.get(1).performedByName());
    }

    @Test
    void unchangedValuesAreNotLogged() {
        EventResponseDto event = createEvent();

        eventService.updateStatus(event.getId(), EventStatus.OPEN);
        eventService.updatePublishState(event.getId(), false);

        assertEquals(1, eventService.getHistory(event.getId()).size());
    }

    @Test
    void managerCanCorrectDetailsInsideTheReserve() {
        EventResponseDto event = createEvent();
        EventUpdateRequestDto update = new EventUpdateRequestDto();
        update.setType(EventType.ROCKFALL);
        update.setDescription("  Loose rocks on the lower trail  ");

        EventResponseDto updated = eventService.updateDetails(event.getId(), update);

        assertEquals(EventType.ROCKFALL, updated.getType());
        assertEquals("Loose rocks on the lower trail", updated.getDescription());
        assertEquals("Changed type OTHER to ROCKFALL, description", eventService.getHistory(event.getId()).get(0).note());
    }

    @Test
    void locationOutsideTheReserveIsRejected() {
        EventResponseDto event = createEvent();
        EventUpdateRequestDto update = new EventUpdateRequestDto();
        update.setLatitude(reserve.getArea().getMaxLatitude() + 1);
        update.setLongitude(reserve.getArea().getMaxLongitude());

        assertThrows(IllegalArgumentException.class, () -> eventService.updateDetails(event.getId(), update));
    }

    @Test
    void otherManagersCannotReadTheHistory() {
        EventResponseDto event = createEvent();
        signInAs(saveManager("other.manager@example.com"));

        assertThrows(AccessDeniedException.class, () -> eventService.getHistory(event.getId()));
    }

    // Helper methods
    private EventResponseDto createEvent() {
        EventRequestDto request = new EventRequestDto(
                reserve.getId(),
                EventPriority.MEDIUM,
                EventStatus.OPEN,
                EventType.OTHER,
                "Fallen branch",
                reserve.getCenterLatitude(),
                reserve.getCenterLongitude(),
                false,
                null
        );
        return eventService.create(request);
    }

    private User saveManager(String email) {
        User user = new User();
        user.setName("Manager " + email);
        user.setEmail(email);
        user.setPasswordHash("not-used");
        user.setRole(UserRole.MANAGER);
        return userRepository.save(user);
    }

    private void signInAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(user.getId(), user.getEmail(), user.getRole().name()),
                null,
                List.of()
        ));
    }
}
