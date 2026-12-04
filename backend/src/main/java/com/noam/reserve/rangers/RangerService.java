package com.noam.reserve.rangers;

import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventRepository;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.rangers.dto.RangerAssignmentDto;
import com.noam.reserve.rangers.dto.RangerRequestDto;
import com.noam.reserve.rangers.dto.RangerResponseDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Managers keep the roster of the rangers in their own reserves
@Service
public class RangerService {

    private static final String PHONE_PATTERN = "^\\+?[0-9]{7,15}$";

    private final RangerRepository rangerRepository;
    private final ReserveRepository reserveRepository;
    private final EventRepository eventRepository;
    private final CurrentUserService currentUserService;

    public RangerService(RangerRepository rangerRepository, ReserveRepository reserveRepository,
                         EventRepository eventRepository, CurrentUserService currentUserService) {
        this.rangerRepository = rangerRepository;
        this.reserveRepository = reserveRepository;
        this.eventRepository = eventRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public List<RangerResponseDto> getMyRangers(Long reserveId) {
        User manager = currentUserService.getRequiredManager();
        List<Ranger> rangers = reserveId == null
                ? rangerRepository.findByReserveManagerIdOrderByFullNameAsc(manager.getId())
                : rangerRepository.findByReserveIdInOrderByFullNameAsc(List.of(getManagedReserve(reserveId, manager).getId()));
        return toResponses(rangers);
    }

    @Transactional
    public RangerResponseDto create(RangerRequestDto request) {
        if (request.getReserveId() == null) {
            throw new IllegalArgumentException("Choose the reserve the ranger works in");
        }
        Reserve reserve = getManagedReserve(request.getReserveId(), currentUserService.getRequiredManager());
        String phone = normalizePhone(request.getPhone());
        if (rangerRepository.existsByReserveIdAndPhone(reserve.getId(), phone)) {
            throw new ConflictException("A ranger with this phone number already works in this reserve");
        }

        RangerStatus status = request.getStatus() == null ? RangerStatus.AVAILABLE : request.getStatus();
        Ranger ranger = new Ranger(reserve, request.getFullName().trim(), phone, normalizeText(request.getNotes()), status);
        return toResponse(rangerRepository.save(ranger), List.of());
    }

    @Transactional
    public RangerResponseDto update(Long rangerId, RangerRequestDto request) {
        Ranger ranger = getManagedRanger(rangerId);
        if (request.getReserveId() != null && !request.getReserveId().equals(ranger.getReserve().getId())) {
            throw new IllegalArgumentException("A ranger cannot be moved to another reserve");
        }
        String phone = normalizePhone(request.getPhone());
        if (rangerRepository.existsByReserveIdAndPhoneAndIdNot(ranger.getReserve().getId(), phone, rangerId)) {
            throw new ConflictException("A ranger with this phone number already works in this reserve");
        }

        ranger.setFullName(request.getFullName().trim());
        ranger.setPhone(phone);
        ranger.setNotes(normalizeText(request.getNotes()));
        ranger.changeStatus(request.getStatus());
        return toResponses(List.of(ranger)).get(0);
    }

    @Transactional
    public RangerResponseDto updateStatus(Long rangerId, RangerStatus status) {
        Ranger ranger = getManagedRanger(rangerId);
        ranger.changeStatus(status);
        return toResponses(List.of(ranger)).get(0);
    }

    // closed events keep the ranger's name in their history, only the link is removed
    @Transactional
    public void delete(Long rangerId) {
        Ranger ranger = getManagedRanger(rangerId);
        if (eventRepository.existsByAssignedRangerIdAndStatusNot(rangerId, EventStatus.CLOSED)) {
            throw new ConflictException(ranger.getFullName() + " still handles open reports. Reassign or close them first.");
        }
        eventRepository.clearAssignedRanger(rangerId);
        rangerRepository.deleteById(rangerId);
    }

    // Helper methods
    private Reserve getManagedReserve(Long reserveId, User manager) {
        Reserve reserve = reserveRepository.findById(reserveId)
                .orElseThrow(() -> new NotFoundException("Reserve not found: " + reserveId));
        if (reserve.getManager() == null || !reserve.getManager().getId().equals(manager.getId())) {
            throw new AccessDeniedException("No access to requested reserve");
        }
        return reserve;
    }

    private Ranger getManagedRanger(Long rangerId) {
        User manager = currentUserService.getRequiredManager();
        Ranger ranger = rangerRepository.findWithReserveById(rangerId)
                .orElseThrow(() -> new NotFoundException("Ranger not found: " + rangerId));
        Reserve reserve = ranger.getReserve();
        if (reserve.getManager() == null || !reserve.getManager().getId().equals(manager.getId())) {
            throw new AccessDeniedException("No access to this ranger");
        }
        return ranger;
    }

    // "050-123 4567" and "0501234567" are the same number
    private String normalizePhone(String phone) {
        String normalized = phone == null ? "" : phone.trim().replaceAll("[\\s().-]", "");
        if (!normalized.matches(PHONE_PATTERN)) {
            throw new IllegalArgumentException("Enter a valid phone number, for example 050-1234567");
        }
        return normalized;
    }

    private String normalizeText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private List<RangerResponseDto> toResponses(List<Ranger> rangers) {
        if (rangers.isEmpty()) {
            return List.of();
        }

        List<Long> rangerIds = rangers.stream().map(Ranger::getId).toList();
        Map<Long, List<RangerAssignmentDto>> assignmentsByRanger = new HashMap<>();
        for (Event event : eventRepository.findByAssignedRangerIdInAndStatusNotOrderByCreatedAtDesc(rangerIds, EventStatus.CLOSED)) {
            assignmentsByRanger
                    .computeIfAbsent(event.getAssignedRanger().getId(), id -> new ArrayList<>())
                    .add(new RangerAssignmentDto(event.getId(), event.getType(), event.getPriority(), event.getStatus(),
                            event.getDescription(), event.getCreatedAt()));
        }

        return rangers.stream()
                .map(ranger -> toResponse(ranger, assignmentsByRanger.getOrDefault(ranger.getId(), List.of())))
                .toList();
    }

    private RangerResponseDto toResponse(Ranger ranger, List<RangerAssignmentDto> assignments) {
        Reserve reserve = ranger.getReserve();
        return new RangerResponseDto(
                ranger.getId(),
                reserve.getId(),
                reserve.getDisplayName() == null ? reserve.getName() : reserve.getDisplayName(),
                ranger.getFullName(),
                ranger.getPhone(),
                ranger.getNotes(),
                ranger.getStatus(),
                ranger.getStatusUpdatedAt(),
                assignments
        );
    }
}
