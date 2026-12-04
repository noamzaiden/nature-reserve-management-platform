package com.noam.reserve.rangerapp.dto;

import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.events.EventOrigin;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;

import java.time.Instant;
import java.util.List;

// An assignment as the ranger sees it, with everything needed to reach and handle the event
public record RangerTaskDto(
        Long assignmentId,
        AssignmentStatus status,
        String instructions,
        String responseNote,
        String assignedByName,
        Instant offeredAt,
        Instant expiresAt,
        Instant respondedAt,
        Instant finishedAt,
        Long eventId,
        EventType type,
        String typeLabel,
        EventPriority priority,
        EventStatus eventStatus,
        EventOrigin origin,
        String description,
        String reporterName,
        Double latitude,
        Double longitude,
        String reserveName,
        Instant reportedAt,
        List<String> photoUrls
) {
}
