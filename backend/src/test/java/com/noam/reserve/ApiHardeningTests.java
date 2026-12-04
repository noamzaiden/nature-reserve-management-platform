package com.noam.reserve;

import com.noam.reserve.auth.AuthService;
import com.noam.reserve.auth.dto.LoginRequestDto;
import com.noam.reserve.auth.dto.LoginResponseDto;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.login-per-minute=3"
)
class ApiHardeningTests {

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void healthEndpointIsPublic() throws Exception {
        HttpResponse<String> response = get("/actuator/health");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"UP\""));
    }

    @Test
    void invalidParametersReturnJsonError() throws Exception {
        HttpResponse<String> response = get("/api/public/events?reserveId=not-a-number");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("Invalid value 'not-a-number' for parameter 'reserveId'"));
    }

    @Test
    void unknownMediaReturnsNotFound() throws Exception {
        HttpResponse<String> response = get("/api/public/media/missing-file.jpg");

        assertEquals(404, response.statusCode());
    }

    @Test
    void repeatedSignInAttemptsAreRateLimited() throws Exception {
        String body = "{\"email\":\"nobody@example.com\",\"password\":\"wrong-password\"}";

        for (int attempt = 0; attempt < 3; attempt++) {
            assertEquals(401, postJson("/api/auth/login", body).statusCode());
        }
        HttpResponse<String> limited = postJson("/api/auth/login", body);

        assertEquals(429, limited.statusCode());
        assertTrue(limited.headers().firstValue("Retry-After").isPresent());
    }

    @Test
    @Transactional
    void signInIgnoresEmailCase() {
        User manager = new User();
        manager.setName("Case Test");
        manager.setEmail("case.test@example.com");
        manager.setPasswordHash(passwordEncoder.encode("correct-password"));
        manager.setRole(UserRole.MANAGER);
        userRepository.save(manager);

        LoginRequestDto request = new LoginRequestDto();
        request.setEmail("  Case.Test@Example.com ");
        request.setPassword("correct-password");
        LoginResponseDto response = authService.login(request);

        assertNotNull(response.token());
        assertEquals("MANAGER", response.role());
    }

    // Helper methods
    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
