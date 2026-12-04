package com.noam.reserve.auth.dto;

public record LoginResponseDto(String token, String role, Long userId) {
}
