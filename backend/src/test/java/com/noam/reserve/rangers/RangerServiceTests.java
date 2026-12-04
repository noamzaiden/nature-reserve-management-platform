package com.noam.reserve.rangers;

import com.noam.reserve.common.errors.ConflictException;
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

    // Helper methods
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
