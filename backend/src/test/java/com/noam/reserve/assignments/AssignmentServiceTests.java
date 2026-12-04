package com.noam.reserve.assignments;

import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventService;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.rangers.RangerService;
import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.rangers.dto.RangerAccountRequestDto;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Rangers with the app answer offers themselves
@SpringBootTest
@Transactional
class AssignmentServiceTests {

    @Autowired
    private AssignmentService assignmentService;

    @Autowired
    private EventService eventService;

    @Autowired
    private RangerService rangerService;

    @Autowired
    private RangerRepository rangerRepository;

    @Autowired
    private EventAssignmentRepository assignmentRepository;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Reserve reserve;
    private Ranger dana;
    private Ranger amir;

    @BeforeEach
    void setUp() {
        User manager = saveManager("assignment.manager@example.com");
        reserve = reserveRepository.findByManagerIsNullOrderByNameAsc().get(0);
        reserve.setManager(manager);
        signInAs(manager);
        dana = createRangerWithApp("Dana Peretz", "0501112222", "dana.app@example.com");
        amir = createRangerWithApp("Amir Haddad", "0503334444", "amir.app@example.com");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anOfferWaitsForTheRangersAnswer() {
        EventResponseDto offered = offer(createEvent(), dana);

        assertEquals(AssignmentStatus.PENDING, offered.getAssignment().status());
        assertEquals("Check the north gate", offered.getAssignment().instructions());
        assertEquals(EventStatus.OPEN, offered.getStatus());
        assertEquals(RangerStatus.AVAILABLE, dana.getStatus());
    }

    @Test
    void acceptingStartsTheWork() {
        EventResponseDto offered = offer(createEvent(), dana);

        EventAssignment accepted = assignmentService.acceptByRanger(offered.getAssignment().id(), dana);

        assertEquals(AssignmentStatus.ACCEPTED, accepted.getStatus());
        assertEquals(EventStatus.IN_PROGRESS, accepted.getEvent().getStatus());
        assertEquals(RangerStatus.ON_ASSIGNMENT, dana.getStatus());
    }

    @Test
    void decliningNeedsAReasonAndLeavesTheEventFree() {
        EventResponseDto event = createEvent();
        Long assignmentId = offer(event, dana).getAssignment().id();

        assertThrows(IllegalArgumentException.class, () -> assignmentService.declineByRanger(assignmentId, dana, "  "));
        assignmentService.declineByRanger(assignmentId, dana, "Already at the far end of the reserve");

        EventResponseDto after = eventService.getById(event.getId());
        assertNull(after.getAssignment());
        assertEquals(EventStatus.OPEN, after.getStatus());
        assertTrue(eventService.getHistory(event.getId()).stream()
                .anyMatch(entry -> "Dana Peretz: Already at the far end of the reserve".equals(entry.note())));
    }

    @Test
    void completingClosesTheEventAsHandled() {
        EventResponseDto event = createEvent();
        Long assignmentId = offer(event, dana).getAssignment().id();
        assignmentService.acceptByRanger(assignmentId, dana);

        assignmentService.completeByRanger(assignmentId, dana, "Tree cut and cleared");

        EventResponseDto after = eventService.getById(event.getId());
        assertEquals(EventStatus.CLOSED, after.getStatus());
        assertEquals(AssignmentStatus.COMPLETED, after.getAssignment().status());
        assertEquals("Tree cut and cleared", after.getAssignment().responseNote());
        assertEquals(RangerStatus.AVAILABLE, dana.getStatus());
    }

    @Test
    void handingBackReopensTheEventForSomeoneElse() {
        EventResponseDto event = createEvent();
        Long assignmentId = offer(event, dana).getAssignment().id();
        assignmentService.acceptByRanger(assignmentId, dana);

        assignmentService.releaseByRanger(assignmentId, dana, "Need a second ranger with a chainsaw");

        EventResponseDto after = eventService.getById(event.getId());
        assertEquals(EventStatus.OPEN, after.getStatus());
        assertNull(after.getAssignment());
        assertEquals(RangerStatus.AVAILABLE, dana.getStatus());
    }

    @Test
    void rangersCannotAnswerSomeoneElsesOffer() {
        Long assignmentId = offer(createEvent(), dana).getAssignment().id();

        assertThrows(AccessDeniedException.class, () -> assignmentService.acceptByRanger(assignmentId, amir));
    }

    @Test
    void offersNobodyAnswersExpire() {
        EventResponseDto event = createEvent();
        Long assignmentId = offer(event, dana).getAssignment().id();
        jdbcTemplate.update("UPDATE event_assignments SET offered_at = NOW() - INTERVAL '1 hour' WHERE id = ?", assignmentId);

        assertTrue(assignmentService.expireStaleOffers() >= 1);

        assertEquals(AssignmentStatus.EXPIRED, assignmentRepository.findById(assignmentId).orElseThrow().getStatus());
        assertNull(eventService.getById(event.getId()).getAssignment());
    }

    @Test
    void closingTheEventCancelsAWaitingOffer() {
        EventResponseDto event = createEvent();
        Long assignmentId = offer(event, dana).getAssignment().id();

        EventResponseDto closed = eventService.updateStatus(event.getId(), EventStatus.CLOSED);

        assertNull(closed.getAssignment());
        assertEquals(AssignmentStatus.CANCELLED, assignmentRepository.findById(assignmentId).orElseThrow().getStatus());
    }

    @Test
    void markingARangerBusyWithdrawsTheirWaitingOffer() {
        Long assignmentId = offer(createEvent(), dana).getAssignment().id();

        rangerService.updateStatus(dana.getId(), RangerStatus.BUSY);

        assertEquals(AssignmentStatus.DECLINED, assignmentRepository.findById(assignmentId).orElseThrow().getStatus());
    }

    @Test
    void aRangerWithAWaitingOfferCannotGetASecondOne() {
        offer(createEvent(), dana);

        assertThrows(com.noam.reserve.common.errors.ConflictException.class, () -> offer(createEvent(), dana));
    }

    // Helper methods
    private EventResponseDto offer(EventResponseDto event, Ranger ranger) {
        EventAssignmentRequestDto request = new EventAssignmentRequestDto();
        request.setRangerId(ranger.getId());
        request.setInstructions("Check the north gate");
        return eventService.assignRanger(event.getId(), request);
    }

    private EventResponseDto createEvent() {
        return eventService.create(new EventRequestDto(
                reserve.getId(),
                EventPriority.MEDIUM,
                EventStatus.OPEN,
                EventType.BLOCKAGE,
                "Fallen tree on the trail",
                reserve.getCenterLatitude(),
                reserve.getCenterLongitude(),
                false
        ));
    }

    private Ranger createRangerWithApp(String name, String phone, String email) {
        RangerRequestDto request = new RangerRequestDto();
        request.setReserveId(reserve.getId());
        request.setFullName(name);
        request.setPhone(phone);
        RangerResponseDto created = rangerService.create(request);

        RangerAccountRequestDto account = new RangerAccountRequestDto();
        account.setEmail(email);
        account.setPassword("ranger-password-1");
        rangerService.saveAccount(created.id(), account);
        return rangerRepository.findById(created.id()).orElseThrow();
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
