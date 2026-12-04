package com.noam.reserve.security;

public record UserPrincipal(Long id, String email, String role) {
}
