package com.noam.reserve.auth;

import com.noam.reserve.auth.dto.LoginRequestDto;
import com.noam.reserve.auth.dto.LoginResponseDto;
import com.noam.reserve.auth.dto.SignupRequestDto;
import com.noam.reserve.auth.dto.UserProfileDto;
import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.InvalidCredentialsException;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.security.JwtService;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUserService currentUserService;
    private final long rangerSessionSeconds;

    // hash of a random value, checked when the email is unknown
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       CurrentUserService currentUserService,
                       @Value("${app.security.jwt.ranger-expiration-seconds:1209600}") long rangerSessionSeconds) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUserService = currentUserService;
        this.rangerSessionSeconds = rangerSessionSeconds;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public LoginResponseDto login(LoginRequestDto request) {
        String email = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        // always run one hash check so response time does not reveal which emails exist
        String passwordHash = user == null || user.getPasswordHash() == null ? dummyPasswordHash : user.getPasswordHash();
        boolean passwordValid = passwordEncoder.matches(request.getPassword(), passwordHash);

        if (user == null || !passwordValid) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
        if (!user.isEnabled()) {
            throw new InvalidCredentialsException("This account is disabled. Contact your reserve manager.");
        }

        return issueToken(user);
    }

    public LoginResponseDto signup(SignupRequestDto request) {
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(UserRole.MANAGER);

        return issueToken(userRepository.save(user));
    }

    public UserProfileDto me() {
        User user = currentUserService.getRequiredUser();
        return new UserProfileDto(user.getId(), user.getName(), user.getEmail(), user.getRole().name());
    }

    // Helper methods
    // a ranger stays signed in across shifts; the manager can still end it at once by
    // resetting the password or pausing access, which bumps the token version
    private LoginResponseDto issueToken(User user) {
        Map<String, Object> claims = Map.of("role", user.getRole().name(), "userId", user.getId(), "tv", user.getTokenVersion());
        String token = user.getRole() == UserRole.RANGER
                ? jwtService.generateToken(user.getEmail(), claims, rangerSessionSeconds)
                : jwtService.generateToken(user.getEmail(), claims);
        return new LoginResponseDto(token, user.getRole().name(), user.getId());
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
