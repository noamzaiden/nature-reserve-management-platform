package com.noam.reserve.rangers;

import com.noam.reserve.AbstractHttpTest;
import com.noam.reserve.auth.AuthService;
import com.noam.reserve.auth.dto.LoginRequestDto;
import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.InvalidCredentialsException;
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

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RangerAccountTests extends AbstractHttpTest {

    private static final String PASSWORD = "ranger-password-1";

    @Autowired
    private RangerService rangerService;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReserveRepository reserveRepository;

    private User manager;
    private RangerResponseDto ranger;
    private String rangerEmail;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        manager = saveUser("Account Manager", "account.manager." + suffix + "@example.com", UserRole.MANAGER);
        // HTTP tests commit their data, so they all share one reserve instead of using up others
        Reserve reserve = reserveRepository.findByNameIgnoreCase("Rosh HaNikra Nature Reserve").orElseThrow();
        reserve.setManager(manager);
        reserveRepository.save(reserve);

        signInAs(manager);
        RangerRequestDto request = new RangerRequestDto();
        request.setReserveId(reserve.getId());
        request.setFullName("Dana Peretz");
        request.setPhone("050" + Math.abs(suffix.hashCode() % 10_000_000));
        ranger = rangerService.create(request);
        rangerEmail = "dana." + suffix + "@example.com";
        ranger = rangerService.saveAccount(ranger.id(), account(rangerEmail, PASSWORD));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rangersSignInWithTheAccountTheirManagerCreated() {
        assertEquals(rangerEmail, ranger.account().email());
        assertTrue(ranger.account().enabled());
        assertEquals("RANGER", authService.login(login(rangerEmail, PASSWORD)).role());
    }

    @Test
    void rangersStaySignedInForMoreThanOneShift() {
        String token = authService.login(login(rangerEmail, PASSWORD)).token();
        Instant expiresAt = jwtService.parseToken(token).getExpiration().toInstant();

        assertTrue(expiresAt.isAfter(Instant.now().plus(Duration.ofDays(1))));
    }

    @Test
    void rangersCannotUseTheStaffApi() throws Exception {
        String token = tokenFor(rangerEmail);

        assertEquals(403, get("/api/events", "Authorization", "Bearer " + token).statusCode());
        assertEquals(403, get("/api/rangers", "Authorization", "Bearer " + token).statusCode());
        assertEquals(403, get("/api/admin/reserves", "Authorization", "Bearer " + token).statusCode());
    }

    @Test
    void managersCannotUseTheRangerApi() throws Exception {
        String token = jwtService.generateToken(manager.getEmail(), Map.of("role", "MANAGER", "userId", manager.getId(), "tv", 0));

        assertEquals(403, get("/api/ranger/me", "Authorization", "Bearer " + token).statusCode());
    }

    @Test
    void resettingThePasswordSignsTheRangerOutEverywhere() throws Exception {
        String oldToken = tokenFor(rangerEmail);
        assertEquals(200, get("/api/auth/me", "Authorization", "Bearer " + oldToken).statusCode());

        rangerService.saveAccount(ranger.id(), account(rangerEmail, "a-new-password-2"));

        assertEquals(401, get("/api/auth/me", "Authorization", "Bearer " + oldToken).statusCode());
        assertThrows(InvalidCredentialsException.class, () -> authService.login(login(rangerEmail, PASSWORD)));
        assertEquals("RANGER", authService.login(login(rangerEmail, "a-new-password-2")).role());
    }

    @Test
    void disabledAccountsAreSignedOutAndCannotSignIn() throws Exception {
        String token = tokenFor(rangerEmail);

        rangerService.setAccountEnabled(ranger.id(), false);

        assertEquals(401, get("/api/auth/me", "Authorization", "Bearer " + token).statusCode());
        assertThrows(InvalidCredentialsException.class, () -> authService.login(login(rangerEmail, PASSWORD)));

        rangerService.setAccountEnabled(ranger.id(), true);
        assertEquals("RANGER", authService.login(login(rangerEmail, PASSWORD)).role());
    }

    @Test
    void anEmailBelongsToOneAccountOnly() {
        assertThrows(ConflictException.class, () -> rangerService.saveAccount(ranger.id(), account(manager.getEmail(), PASSWORD)));
    }

    @Test
    void removingAccessDeletesTheSignInButKeepsTheRanger() {
        RangerResponseDto updated = rangerService.removeAccount(ranger.id());

        assertEquals(null, updated.account());
        assertTrue(userRepository.findByEmailIgnoreCase(rangerEmail).isEmpty());
        assertThrows(InvalidCredentialsException.class, () -> authService.login(login(rangerEmail, PASSWORD)));
    }

    // Helper methods
    private String tokenFor(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        return jwtService.generateToken(email, Map.of("role", "RANGER", "userId", user.getId(), "tv", user.getTokenVersion()));
    }

    private RangerAccountRequestDto account(String email, String password) {
        RangerAccountRequestDto request = new RangerAccountRequestDto();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private LoginRequestDto login(String email, String password) {
        LoginRequestDto request = new LoginRequestDto();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User saveUser(String name, String email, UserRole role) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-used");
        user.setRole(role);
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
