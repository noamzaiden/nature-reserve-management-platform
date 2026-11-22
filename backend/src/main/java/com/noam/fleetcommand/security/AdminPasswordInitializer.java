package com.noam.fleetcommand.security;

import com.noam.fleetcommand.users.User;
import com.noam.fleetcommand.users.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;

// Replaces the seeded plaintext admin password with a hashed one chosen by the operator
@Component
public class AdminPasswordInitializer implements ApplicationRunner {

    private static final String ADMIN_EMAIL = "admin@reserve.local";
    private static final String SEEDED_PASSWORD = "ChangeMe123!";
    private static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapPassword;

    public AdminPasswordInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                    @Value("${app.security.admin-bootstrap-password:}") String bootstrapPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            return;
        }
        if (bootstrapPassword.length() < MIN_PASSWORD_LENGTH || bootstrapPassword.equals(SEEDED_PASSWORD)) {
            throw new IllegalStateException("ADMIN_BOOTSTRAP_PASSWORD must be a new password of at least 12 characters");
        }

        Optional<User> admin = userRepository.findByEmail(ADMIN_EMAIL);
        if (admin.isEmpty() || isBcryptHash(admin.get().getPasswordHash())) {
            return;
        }

        User user = admin.get();
        user.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        userRepository.save(user);
    }

    // Helper methods
    private boolean isBcryptHash(String value) {
        return value != null && value.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
    }
}
