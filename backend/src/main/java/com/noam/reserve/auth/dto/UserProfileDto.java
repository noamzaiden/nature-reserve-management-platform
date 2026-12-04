package com.noam.reserve.auth.dto;

public record UserProfileDto(Long id, String name, String email, String role) {
}
