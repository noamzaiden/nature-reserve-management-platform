package com.noam.reserve.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final long ONE_MINUTE_MS = 60_000L;

    private final List<String> allowedOrigins;
    private final boolean rateLimitEnabled;
    private final int loginPerMinute;
    private final int signupPerMinute;
    private final int reportsPerMinute;

    public SecurityConfig(@Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins,
                          @Value("${app.rate-limit.enabled:true}") boolean rateLimitEnabled,
                          @Value("${app.rate-limit.login-per-minute:10}") int loginPerMinute,
                          @Value("${app.rate-limit.signup-per-minute:5}") int signupPerMinute,
                          @Value("${app.rate-limit.reports-per-minute:6}") int reportsPerMinute) {
        this.allowedOrigins = parseOrigins(allowedOrigins);
        this.rateLimitEnabled = rateLimitEnabled;
        this.loginPerMinute = loginPerMinute;
        this.signupPerMinute = signupPerMinute;
        this.reportsPerMinute = reportsPerMinute;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        if (rateLimitEnabled) {
            // after CORS, so browsers can read the 429 response
            http.addFilterAfter(createRateLimitFilter(), CorsFilter.class);
        }

        return http
                .cors(cors -> {})
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/error").permitAll()
                        // each role only reaches its own part of the API; services still check ownership
                        .requestMatchers("/api/ranger/**").hasRole("RANGER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/events/**", "/api/reserves/**", "/api/rangers/**", "/api/reserve-requests/**")
                        .hasAnyRole("ADMIN", "MANAGER")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "If-None-Match"));
        configuration.setExposedHeaders(List.of("ETag", "Retry-After"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    // Helper methods
    private RateLimitFilter createRateLimitFilter() {
        return new RateLimitFilter(List.of(
                new RateLimitFilter.Rule("POST", "/api/auth/login", loginPerMinute, ONE_MINUTE_MS),
                new RateLimitFilter.Rule("POST", "/api/auth/signup", signupPerMinute, ONE_MINUTE_MS),
                new RateLimitFilter.Rule("POST", "/api/public/reports", reportsPerMinute, ONE_MINUTE_MS)
        ));
    }

    private List<String> parseOrigins(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }
}
