package com.noam.reserve.events;

import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventHistoryEntryDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.events.dto.EventUpdateRequestDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public ResponseEntity<List<EventResponseDto>> getEvents(
            @RequestParam(required = false) Long reserveId,
            @RequestParam(defaultValue = "30") int closedWithinDays
    ) {
        if (reserveId != null) {
            return ResponseEntity.ok(eventService.getByReserveId(reserveId));
        }
        return ResponseEntity.ok(eventService.getRecentForCurrentManager(closedWithinDays));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponseDto> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getById(id));
    }

    @PostMapping
    public ResponseEntity<EventResponseDto> createEvent(@Valid @RequestBody EventRequestDto request) {
        EventResponseDto created = eventService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<EventHistoryEntryDto>> getEventHistory(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getHistory(id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<EventResponseDto> updateEventDetails(
            @PathVariable Long id,
            @Valid @RequestBody EventUpdateRequestDto request
    ) {
        return ResponseEntity.ok(eventService.updateDetails(id, request));
    }

    @PatchMapping("/{id}/assignment")
    public ResponseEntity<EventResponseDto> assignRanger(
            @PathVariable Long id,
            @Valid @RequestBody EventAssignmentRequestDto request
    ) {
        return ResponseEntity.ok(eventService.assignRanger(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<EventResponseDto> updateEventStatus(
            @PathVariable Long id,
            @RequestParam EventStatus status
    ) {
        return ResponseEntity.ok(eventService.updateStatus(id, status));
    }

    @PatchMapping("/{id}/priority")
    public ResponseEntity<EventResponseDto> updateEventPriority(
            @PathVariable Long id,
            @RequestParam EventPriority priority
    ) {
        return ResponseEntity.ok(eventService.updatePriority(id, priority));
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<EventResponseDto> updatePublishState(
            @PathVariable Long id,
            @RequestParam boolean published
    ) {
        return ResponseEntity.ok(eventService.updatePublishState(id, published));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        eventService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
