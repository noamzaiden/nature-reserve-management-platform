package com.noam.reserve.rangers.dto;

import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.rangers.StatusSource;

import java.time.Instant;
import java.util.List;

public record RangerResponseDto(
        Long id,
        Long reserveId,
        String reserveName,
        String fullName,
        String phone,
        String notes,
        RangerStatus status,
        Instant statusUpdatedAt,
        StatusSource statusChangedBy,
        RangerAccountDto account,
        List<RangerAssignmentDto> assignments
) {
}
