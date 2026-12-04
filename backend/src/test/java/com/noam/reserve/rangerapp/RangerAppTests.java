package com.noam.reserve.rangerapp;

import com.noam.reserve.AbstractHttpTest;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventService;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.rangers.RangerService;
import com.noam.reserve.rangers.dto.RangerAccountRequestDto;
import com.noam.reserve.rangers.dto.RangerRequestDto;
import com.noam.reserve.rangers.dto.RangerResponseDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.JwtService;
import com.noam.reserve.security.UserPrincipal;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The ranger's mobile API, called over HTTP the way the app calls it
class RangerAppTests extends AbstractHttpTest {

    @Autowired
    private RangerService rangerService;

    @Autowired
    private EventService eventService;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private User manager;
    private Reserve reserve;
    private RangerResponseDto ranger;
    private String token;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        manager = new User();
        manager.setName("Maya Levi");
        manager.setEmail("app.manager." + suffix + "@example.com");
        manager.setPasswordHash("not-used");
        manager.setRole(UserRole.MANAGER);
        manager = userRepository.save(manager);
        // HTTP tests commit their data, so they all share one reserve instead of using up others
        reserve = reserveRepository.findByNameIgnoreCase("Yehudia Forest Nature Reserve").orElseThrow();
        reserve.setManager(manager);
        reserveRepository.save(reserve);

        signInAsManager();
        RangerRequestDto request = new RangerRequestDto();
        request.setReserveId(reserve.getId());
        request.setFullName("Dana Peretz");
        request.setPhone("052" + Math.abs(suffix.hashCode() % 10_000_000));
        ranger = rangerService.create(request);
        RangerAccountRequestDto account = new RangerAccountRequestDto();
        String email = "dana.app." + suffix + "@example.com";
        account.setEmail(email);
        account.setPassword("ranger-password-1");
        rangerService.saveAccount(ranger.id(), account);

        User rangerUser = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        token = jwtService.generateToken(email, Map.of("role", "RANGER", "userId", rangerUser.getId(), "tv", rangerUser.getTokenVersion()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void meShowsTheRangersReserveAndStatusAndSupportsEtags() throws Exception {
        HttpResponse<String> first = send("GET", "/api/ranger/me", null, token);
        String etag = first.headers().firstValue("ETag").orElseThrow();
        HttpResponse<String> second = send("GET", "/api/ranger/me", null, token, "If-None-Match", etag);

        assertEquals(200, first.statusCode());
        assertTrue(first.body().contains("\"fullName\":\"Dana Peretz\""));
        assertTrue(first.body().contains("\"status\":\"AVAILABLE\""));
        assertEquals(304, second.statusCode());
    }

    @Test
    void usingTheAppRecordsThatTheRangerIsInTouch() throws Exception {
        send("GET", "/api/ranger/me", null, token);

        signInAsManager();
        RangerResponseDto seen = rangerService.getMyRangers(reserve.getId()).stream()
                .filter(candidate -> candidate.id().equals(ranger.id()))
                .findFirst()
                .orElseThrow();

        assertNotNull(seen.account().lastSeenAt());
    }

    @Test
    void rangersRunTheirOwnShiftAndAvailability() throws Exception {
        assertTrue(send("POST", "/api/ranger/me/shift/end", null, token).body().contains("\"status\":\"OFF_DUTY\""));
        assertEquals(409, send("PUT", "/api/ranger/me/availability", "{\"available\":true}", token).statusCode());

        assertTrue(send("POST", "/api/ranger/me/shift/start", null, token).body().contains("\"status\":\"AVAILABLE\""));
        HttpResponse<String> busy = send("PUT", "/api/ranger/me/availability", "{\"available\":false}", token);

        assertTrue(busy.body().contains("\"status\":\"BUSY\""));
        assertTrue(busy.body().contains("\"onShift\":true"));
    }

    @Test
    void aRangerAcceptsAndFinishesAnAssignmentFromTheApp() throws Exception {
        Long assignmentId = offerTo(ranger.id()).getAssignment().id();

        HttpResponse<String> offered = send("GET", "/api/ranger/me", null, token);
        assertTrue(offered.body().contains("\"pendingOffer\":{\"assignmentId\":" + assignmentId));
        assertTrue(offered.body().contains("\"instructions\":\"Bring the saw\""));

        HttpResponse<String> accepted = send("POST", "/api/ranger/assignments/" + assignmentId + "/accept", null, token);
        assertTrue(accepted.body().contains("\"status\":\"ON_ASSIGNMENT\""));
        assertTrue(accepted.body().contains("\"activeTask\":{\"assignmentId\":" + assignmentId));

        assertEquals(409, send("POST", "/api/ranger/me/shift/end", null, token).statusCode());

        HttpResponse<String> done = send("POST", "/api/ranger/assignments/" + assignmentId + "/complete",
                "{\"note\":\"Cleared the trail\"}", token);
        assertEquals(200, done.statusCode());
        assertTrue(done.body().contains("\"status\":\"AVAILABLE\""));
        assertTrue(done.body().contains("\"activeTask\":null"));
    }

    @Test
    void decliningRequiresAReason() throws Exception {
        Long assignmentId = offerTo(ranger.id()).getAssignment().id();

        assertEquals(400, send("POST", "/api/ranger/assignments/" + assignmentId + "/decline", "{\"note\":\"\"}", token).statusCode());
        HttpResponse<String> declined = send("POST", "/api/ranger/assignments/" + assignmentId + "/decline",
                "{\"note\":\"Already handling a lost hiker\"}", token);

        assertEquals(200, declined.statusCode());
        assertTrue(declined.body().contains("\"pendingOffer\":null"));
    }

    @Test
    void endingTheShiftWithAWaitingOfferDeclinesIt() throws Exception {
        offerTo(ranger.id());

        HttpResponse<String> ended = send("POST", "/api/ranger/me/shift/end", null, token);

        assertTrue(ended.body().contains("\"status\":\"OFF_DUTY\""));
        assertTrue(ended.body().contains("\"pendingOffer\":null"));
    }

    // Helper methods
    private EventResponseDto offerTo(Long rangerId) {
        signInAsManager();
        EventResponseDto event = eventService.create(new EventRequestDto(reserve.getId(), EventPriority.MEDIUM, EventStatus.OPEN,
                EventType.BLOCKAGE, "Fallen tree", reserve.getCenterLatitude(), reserve.getCenterLongitude(), false));
        EventAssignmentRequestDto request = new EventAssignmentRequestDto();
        request.setRangerId(rangerId);
        request.setInstructions("Bring the saw");
        EventResponseDto offered = eventService.assignRanger(event.getId(), request);
        SecurityContextHolder.clearContext();
        return offered;
    }

    private void signInAsManager() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(manager.getId(), manager.getEmail(), manager.getRole().name()),
                null,
                List.of()
        ));
    }
}
