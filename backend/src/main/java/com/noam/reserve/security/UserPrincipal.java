package com.noam.reserve.security;

public record UserPrincipal(Long id, String email, String role, int tokenVersion) {

    public UserPrincipal(Long id, String email, String role) {
        this(id, email, role, 0);
    }
}
