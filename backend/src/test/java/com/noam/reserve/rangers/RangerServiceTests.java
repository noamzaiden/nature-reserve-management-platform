package com.noam.reserve.rangers;

import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventService;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.rangers.dto.RangerRequestDto;
import com.noam.reserve.rangers.dto.RangerResponseDto;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class RangerServiceTests {

    @Autowired
    private RangerService rangerService;

    @Autowired
    private EventService eventService;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    private Reserve reserve;
    private Reserve otherReserve;
    private User manager;
    private User otherManager;

    @BeforeEach
    void setUp() {
        manager = saveManager("ranger.manager@example.com");
        otherManager = saveManager("ranger.other@example.com");
        List<Reserve> unassigned = reserveRepository.findByManagerIsNullOrderByNameAsc();
        reserve = unassigned.get(0);
        reserve.setManager(manager);
        otherReserve = unassigned.get(1);
        otherReserve.setManager(otherManager);
        signInAs(manager);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void managersOnlySeeTheRangersOfTheirOwnReserves() {
        rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        signInAs(otherManager);
        rangerService.create(request(otherReserve.getId(), "Amir Haddad", "050-333-4444"));

        List<RangerResponseDto> visible = rangerService.getMyRangers(null);

        assertEquals(1, visible.size());
        assertEquals("Amir Haddad", visible.get(0).fullName());
        assertThrows(AccessDeniedException.class, () -> rangerService.getMyRangers(reserve.getId()));
    }

    @Test
    void newRangersStartAvailableWithANormalizedPhone() {
        RangerResponseDto created = rangerService.create(request(reserve.getId(), "  Dana Peretz ", "050-111 2222"));

        assertEquals("Dana Peretz", created.fullName());
        assertEquals("0501112222", created.phone());
        assertEquals(RangerStatus.AVAILABLE, created.status());
        assertTrue(created.assignments().isEmpty());
    }

    @Test
    void phoneNumbersAreUniqueWithinAReserve() {
        rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));

        assertThrows(ConflictException.class, () -> rangerService.create(request(reserve.getId(), "Someone Else", "0501112222")));
    }

    @Test
    void invalidPhoneNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> rangerService.create(request(reserve.getId(), "Dana Peretz", "call me")));
    }

    @Test
    void managersCannotAddRangersToAnotherManagersReserve() {
        assertThrows(AccessDeniedException.class, () -> rangerService.create(request(otherReserve.getId(), "Dana Peretz", "050-111-2222")));
    }

    @Test
    void otherManagersCannotChangeOrDeleteARanger() {
        RangerResponseDto created = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        signInAs(otherManager);

        assertThrows(AccessDeniedException.class, () -> rangerService.updateStatus(created.id(), RangerStatus.OFF_DUTY));
        assertThrows(AccessDeniedException.class, () -> rangerService.delete(created.id()));
    }

    @Test
    void statusChangesRecordWhenTheyHappened() {
        RangerResponseDto created = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));

        RangerResponseDto updated = rangerService.updateStatus(created.id(), RangerStatus.OFF_DUTY);

        assertEquals(RangerStatus.OFF_DUTY, updated.status());
        assertTrue(!updated.statusUpdatedAt().isBefore(created.statusUpdatedAt()));
    }

    // Assignment and availability

    @Test
    void assigningARangerStartsWorkOnTheEvent() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto event = createEvent();

        EventResponseDto assigned = eventService.assignRanger(event.getId(), assignment(ranger.id()));
        RangerResponseDto busyRanger = findRanger(ranger.id());

        assertEquals("Dana Peretz", assigned.getAssignment().rangerName());
        assertEquals(AssignmentStatus.ACCEPTED, assigned.getAssignment().status());
        assertEquals(EventStatus.IN_PROGRESS, assigned.getStatus());
        assertTrue(assigned.getUpdatedAt().isAfter(event.getUpdatedAt()));
        assertEquals(RangerStatus.ON_ASSIGNMENT, busyRanger.status());
        assertEquals(event.getId(), busyRanger.assignments().get(0).eventId());
        assertTrue(eventService.getHistory(event.getId()).stream().anyMatch(entry -> entry.action().equals("ASSIGNMENT_ACCEPTED")));
    }

    @Test
    void closingTheEventMakesTheRangerAvailableAgain() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto event = createEvent();
        eventService.assignRanger(event.getId(), assignment(ranger.id()));

        EventResponseDto closed = eventService.updateStatus(event.getId(), EventStatus.CLOSED);
        RangerResponseDto freedRanger = findRanger(ranger.id());

        assertEquals(RangerStatus.AVAILABLE, freedRanger.status());
        assertTrue(freedRanger.assignments().isEmpty());
        assertEquals("Dana Peretz", closed.getAssignment().rangerName());
        assertEquals(AssignmentStatus.COMPLETED, closed.getAssignment().status());
    }

    @Test
    void aRangerAlreadyOnAReportCannotBeSentAgain() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto first = createEvent();
        EventResponseDto second = createEvent();
        eventService.assignRanger(first.getId(), assignment(ranger.id()));

        assertThrows(ConflictException.class, () -> eventService.assignRanger(second.getId(), assignment(ranger.id())));
    }

    @Test
    void managersCannotMarkARangerAsOnAReport() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));

        assertThrows(IllegalArgumentException.class, () -> rangerService.updateStatus(ranger.id(), RangerStatus.ON_ASSIGNMENT));
    }

    @Test
    void aRangerHandlingAReportKeepsTheirStatusUntilItEnds() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto event = createEvent();
        eventService.assignRanger(event.getId(), assignment(ranger.id()));

        assertThrows(ConflictException.class, () -> rangerService.updateStatus(ranger.id(), RangerStatus.OFF_DUTY));
    }

    @Test
    void reassigningReleasesThePreviousRanger() {
        RangerResponseDto dana = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        RangerResponseDto amir = rangerService.create(request(reserve.getId(), "Amir Haddad", "050-333-4444"));
        EventResponseDto event = createEvent();
        eventService.assignRanger(event.getId(), assignment(dana.id()));

        eventService.assignRanger(event.getId(), assignment(amir.id()));

        assertEquals(RangerStatus.AVAILABLE, findRanger(dana.id()).status());
        assertEquals(RangerStatus.ON_ASSIGNMENT, findRanger(amir.id()).status());
    }

    @Test
    void aReopenedEventStartsWithoutARanger() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto event = createEvent();
        eventService.assignRanger(event.getId(), assignment(ranger.id()));
        eventService.updateStatus(event.getId(), EventStatus.CLOSED);

        EventResponseDto reopened = eventService.updateStatus(event.getId(), EventStatus.OPEN);

        assertEquals(null, reopened.getAssignment());
        assertEquals(RangerStatus.AVAILABLE, findRanger(ranger.id()).status());
    }

    @Test
    void rangersFromAnotherReserveCannotBeAssigned() {
        signInAs(otherManager);
        RangerResponseDto outsider = rangerService.create(request(otherReserve.getId(), "Amir Haddad", "050-333-4444"));
        signInAs(manager);
        EventResponseDto event = createEvent();

        assertThrows(IllegalArgumentException.class, () -> eventService.assignRanger(event.getId(), assignment(outsider.id())));
    }

    @Test
    void offDutyRangersCannotBeAssigned() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        rangerService.updateStatus(ranger.id(), RangerStatus.OFF_DUTY);
        EventResponseDto event = createEvent();

        assertThrows(ConflictException.class, () -> eventService.assignRanger(event.getId(), assignment(ranger.id())));
    }

    @Test
    void aRangerWithOpenEventsCannotBeDeleted() {
        RangerResponseDto ranger = rangerService.create(request(reserve.getId(), "Dana Peretz", "050-111-2222"));
        EventResponseDto event = createEvent();
        eventService.assignRanger(event.getId(), assignment(ranger.id()));

        assertThrows(ConflictException.class, () -> rangerService.delete(ranger.id()));

        eventService.updateStatus(event.getId(), EventStatus.CLOSED);
        rangerService.delete(ranger.id());
        assertTrue(rangerService.getMyRangers(null).isEmpty());
    }

    // Helper methods
    private EventResponseDto createEvent() {
        return eventService.create(new EventRequestDto(
                reserve.getId(),
                EventPriority.HIGH,
                EventStatus.OPEN,
                EventType.FIRE,
                "Smoke near the trail",
                reserve.getCenterLatitude(),
                reserve.getCenterLongitude(),
                false
        ));
    }

    private EventAssignmentRequestDto assignment(Long rangerId) {
        EventAssignmentRequestDto request = new EventAssignmentRequestDto();
        request.setRangerId(rangerId);
        return request;
    }

    private RangerResponseDto findRanger(Long rangerId) {
        return rangerService.getMyRangers(null).stream()
                .filter(ranger -> ranger.id().equals(rangerId))
                .findFirst()
                .orElseThrow();
    }

    private RangerRequestDto request(Long reserveId, String fullName, String phone) {
        RangerRequestDto request = new RangerRequestDto();
        request.setReserveId(reserveId);
        request.setFullName(fullName);
        request.setPhone(phone);
        return request;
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
