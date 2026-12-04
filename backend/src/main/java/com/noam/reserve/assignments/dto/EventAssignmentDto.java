package com.noam.reserve.assignments.dto;

import com.noam.reserve.assignments.AssignmentStatus;

import java.time.Instant;

public record EventAssignmentDto(
        Long id,
        Long rangerId,
        String rangerName,
        AssignmentStatus status,
        String instructions,
        String responseNote,
        Instant offeredAt,
        Instant respondedAt,
        Instant finishedAt
) {
}
