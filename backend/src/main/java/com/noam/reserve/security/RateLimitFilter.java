package com.noam.reserve.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Limits how often one client can hit the endpoints that are open to the public
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final List<Rule> rules;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(List<Rule> rules) {
        this.rules = rules;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Rule rule = findRule(request);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        String key = rule.path() + "|" + request.getRemoteAddr();
        Window window = windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startMillis() >= rule.windowMillis()) {
                return new Window(now, 1);
            }
            return new Window(current.startMillis(), current.count() + 1);
        });

        if (window.count() > rule.maxRequests()) {
            long retryAfterSeconds = Math.max(1L, (window.startMillis() + rule.windowMillis() - now) / 1000L);
            writeTooManyRequests(request, response, retryAfterSeconds);
            return;
        }

        removeExpiredWindows(now);
        filterChain.doFilter(request, response);
    }

    // Helper methods
    private Rule findRule(HttpServletRequest request) {
        for (Rule rule : rules) {
            if (rule.method().equalsIgnoreCase(request.getMethod()) && rule.path().equals(request.getRequestURI())) {
                return rule;
            }
        }
        return null;
    }

    private void removeExpiredWindows(long now) {
        if (windows.size() < MAX_TRACKED_CLIENTS) {
            return;
        }
        long longestWindow = rules.stream().mapToLong(Rule::windowMillis).max().orElse(0L);
        windows.values().removeIf(window -> now - window.startMillis() >= longestWindow);
    }

    private void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
            throws IOException {
        HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
        response.setStatus(status.value());
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\","
                + "\"status\":" + status.value() + ","
                + "\"error\":\"" + status.getReasonPhrase() + "\","
                + "\"message\":\"Too many requests. Try again in " + retryAfterSeconds + " seconds.\","
                + "\"path\":\"" + request.getRequestURI() + "\"}");
    }

    public record Rule(String method, String path, int maxRequests, long windowMillis) {
    }

    private record Window(long startMillis, int count) {
    }
}
