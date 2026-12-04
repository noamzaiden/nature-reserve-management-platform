package com.noam.reserve.notifications;

import com.noam.reserve.assignments.AssignmentService;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventService;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.notifications.dto.NotificationDto;
import com.noam.reserve.notifications.dto.NotificationInboxDto;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.rangers.RangerService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class NotificationTests {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AssignmentService assignmentService;

    @Autowired
    private EventService eventService;

    @Autowired
    private RangerService rangerService;

    @Autowired
    private RangerRepository rangerRepository;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User manager;
    private Reserve reserve;
    private Ranger dana;

    @BeforeEach
    void setUp() {
        manager = saveManager("notify.manager@example.com");
        reserve = reserveRepository.findByManagerIsNullOrderByNameAsc().get(0);
        reserve.setManager(manager);
        signInAs(manager);
        dana = createRanger("Dana Peretz", "0501112222", "dana.notify@example.com");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anOfferReachesTheRangerWithTheInstructions() {
        offer(createEvent(), dana);

        NotificationInboxDto inbox = inboxOf(dana.getUser());

        assertEquals(1, inbox.unreadCount());
        NotificationDto offered = inbox.items().get(0);
        assertEquals(NotificationType.ASSIGNMENT_OFFERED, offered.type());
        assertEquals("New assignment: Blocked trail", offered.title());
        assertTrue(offered.body().contains("Bring the saw"));
    }

    @Test
    void aDeclineReachesTheManagerWithTheReason() {
        Long assignmentId = offer(createEvent(), dana).getAssignment().id();
        assignmentService.declineByRanger(assignmentId, dana, "My vehicle broke down");

        NotificationDto declined = inboxOf(manager).items().get(0);

        assertEquals(NotificationType.ASSIGNMENT_DECLINED, declined.type());
        assertEquals("Dana Peretz declined: Blocked trail", declined.title());
        assertEquals("My vehicle broke down", declined.body());
    }

    @Test
    void peopleAreNotNotifiedAboutTheirOwnActions() {
        Ranger withoutApp = createRanger("Amir Haddad", "0503334444", null);

        offer(createEvent(), withoutApp);

        assertEquals(0, inboxOf(manager).unreadCount());
    }

    @Test
    void anExpiredOfferIsReportedToBothSides() {
        Long assignmentId = offer(createEvent(), dana).getAssignment().id();
        jdbcTemplate.update("UPDATE event_assignments SET offered_at = NOW() - INTERVAL '1 hour' WHERE id = ?", assignmentId);

        assignmentService.expireStaleOffers();

        assertEquals(NotificationType.ASSIGNMENT_EXPIRED, inboxOf(manager).items().get(0).type());
        assertEquals(NotificationType.ASSIGNMENT_EXPIRED, inboxOf(dana.getUser()).items().get(0).type());
    }

    @Test
    void markingNotificationsReadClearsTheCount() {
        offer(createEvent(), dana);
        signInAs(dana.getUser());

        NotificationInboxDto inbox = notificationService.markMyNotificationsRead(null);

        assertEquals(0, inbox.unreadCount());
        assertTrue(inbox.items().get(0).read());
    }

    // Helper methods
    private NotificationInboxDto inboxOf(User user) {
        signInAs(user);
        NotificationInboxDto inbox = notificationService.getMyInbox();
        signInAs(manager);
        return inbox;
    }

    private EventResponseDto offer(EventResponseDto event, Ranger ranger) {
        EventAssignmentRequestDto request = new EventAssignmentRequestDto();
        request.setRangerId(ranger.getId());
        request.setInstructions("Bring the saw");
        return eventService.assignRanger(event.getId(), request);
    }

    private EventResponseDto createEvent() {
        return eventService.create(new EventRequestDto(reserve.getId(), EventPriority.MEDIUM, EventStatus.OPEN,
                EventType.BLOCKAGE, "Fallen tree", reserve.getCenterLatitude(), reserve.getCenterLongitude(), false));
    }

    private Ranger createRanger(String name, String phone, String email) {
        RangerRequestDto request = new RangerRequestDto();
        request.setReserveId(reserve.getId());
        request.setFullName(name);
        request.setPhone(phone);
        RangerResponseDto created = rangerService.create(request);
        if (email != null) {
            RangerAccountRequestDto account = new RangerAccountRequestDto();
            account.setEmail(email);
            account.setPassword("ranger-password-1");
            rangerService.saveAccount(created.id(), account);
        }
        return rangerRepository.findById(created.id()).orElseThrow();
    }

    private User saveManager(String email) {
        User user = new User();
        user.setName("Maya Levi");
        user.setEmail(email);
        user.setPasswordHash("not-used");
        user.setRole(UserRole.MANAGER);
        return userRepository.save(user);
    }

    private void signInAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(user.getId(), user.getEmail(), user.getRole().name(), user.getTokenVersion()),
                null,
                List.of()
        ));
    }
}
