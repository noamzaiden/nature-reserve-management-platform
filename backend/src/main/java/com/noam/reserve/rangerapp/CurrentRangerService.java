package com.noam.reserve.rangerapp;

import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

// Resolves the signed-in ranger and records that their app is in touch
@Service
public class CurrentRangerService {

    private static final long PRESENCE_WRITE_INTERVAL_SECONDS = 60;

    private final CurrentUserService currentUserService;
    private final RangerRepository rangerRepository;

    public CurrentRangerService(CurrentUserService currentUserService, RangerRepository rangerRepository) {
        this.currentUserService = currentUserService;
        this.rangerRepository = rangerRepository;
    }

    @Transactional
    public Ranger getRequiredRanger() {
        User user = currentUserService.getRequiredUser();
        if (user.getRole() != UserRole.RANGER) {
            throw new AccessDeniedException("Ranger access is required");
        }
        // recorded before the ranger is loaded, so a later save in this request cannot write an old value back
        Instant now = Instant.now();
        rangerRepository.touchLastSeen(user.getId(), now, now.minus(PRESENCE_WRITE_INTERVAL_SECONDS, ChronoUnit.SECONDS));
        return rangerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new AccessDeniedException("This account is not linked to a ranger"));
    }
}
