package com.noam.reserve.rangers;

import com.noam.reserve.assignments.AssignmentService;
import com.noam.reserve.assignments.AssignmentStatus;
import com.noam.reserve.assignments.EventAssignment;
import com.noam.reserve.assignments.EventAssignmentRepository;
import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.Event;
import com.noam.reserve.rangers.dto.RangerAccountDto;
import com.noam.reserve.rangers.dto.RangerAccountRequestDto;
import com.noam.reserve.rangers.dto.RangerAssignmentDto;
import com.noam.reserve.rangers.dto.RangerRequestDto;
import com.noam.reserve.rangers.dto.RangerResponseDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Managers keep the roster of the rangers in their own reserves
@Service
public class RangerService {

    private static final String PHONE_PATTERN = "^\\+?[0-9]{7,15}$";

    private final RangerRepository rangerRepository;
    private final ReserveRepository reserveRepository;
    private final EventAssignmentRepository assignmentRepository;
    private final AssignmentService assignmentService;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RangerStatusService rangerStatusService;

    public RangerService(RangerRepository rangerRepository, ReserveRepository reserveRepository,
                         EventAssignmentRepository assignmentRepository, AssignmentService assignmentService,
                         CurrentUserService currentUserService,
                         UserRepository userRepository, PasswordEncoder passwordEncoder,
                         RangerStatusService rangerStatusService) {
        this.rangerRepository = rangerRepository;
        this.reserveRepository = reserveRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentService = assignmentService;
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.rangerStatusService = rangerStatusService;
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
        rejectManualAssignmentStatus(status);
        Ranger ranger = new Ranger(reserve, request.getFullName().trim(), phone, normalizeText(request.getNotes()), status);
        Ranger saved = rangerRepository.save(ranger);
        rangerStatusService.recordFirstStatus(saved, StatusSource.MANAGER);
        return toResponse(saved, List.of());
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
        if (ranger.hasAppAccount()) {
            ranger.getUser().setName(ranger.getFullName());
        }
        ranger.setPhone(phone);
        ranger.setNotes(normalizeText(request.getNotes()));
        if (request.getStatus() != null) {
            applyManagerStatus(ranger, request.getStatus());
        }
        return toResponses(List.of(ranger)).get(0);
    }

    @Transactional
    public RangerResponseDto updateStatus(Long rangerId, RangerStatus status) {
        Ranger ranger = getManagedRanger(rangerId);
        applyManagerStatus(ranger, status);
        return toResponses(List.of(ranger)).get(0);
    }

    // closed events keep the ranger's name in their history, only the link is removed
    @Transactional
    public void delete(Long rangerId) {
        Ranger ranger = getManagedRanger(rangerId);
        if (assignmentRepository.existsByRangerIdAndStatusIn(rangerId, AssignmentStatus.OPEN)) {
            throw new ConflictException(ranger.getFullName() + " still has an open assignment. Reassign or close it first.");
        }
        User account = ranger.getUser();
        assignmentRepository.detachEventsFromRanger(rangerId);
        rangerRepository.deleteById(rangerId);
        if (account != null) {
            userRepository.deleteById(account.getId());
        }
    }

    // App access

    // creates the ranger's sign-in, or changes its email or password; any change signs the ranger out
    @Transactional
    public RangerResponseDto saveAccount(Long rangerId, RangerAccountRequestDto request) {
        Ranger ranger = getManagedRanger(rangerId);
        User account = ranger.getUser();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(email)
                .filter(existing -> account == null || !existing.getId().equals(account.getId()))
                .ifPresent(existing -> {
                    throw new ConflictException("This email is already used by another account");
                });

        if (account == null) {
            if (request.getPassword() == null || request.getPassword().isBlank()) {
                throw new IllegalArgumentException("Set a password for the new account");
            }
            User created = new User();
            created.setName(ranger.getFullName());
            created.setEmail(email);
            created.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            created.setRole(UserRole.RANGER);
            ranger.setUser(userRepository.save(created));
        } else {
            boolean isChanged = !email.equals(account.getEmail());
            account.setEmail(email);
            if (request.getPassword() != null && !request.getPassword().isBlank()) {
                account.setPasswordHash(passwordEncoder.encode(request.getPassword()));
                isChanged = true;
            }
            if (isChanged) {
                account.revokeTokens();
            }
        }
        return toResponses(List.of(ranger)).get(0);
    }

    // a disabled ranger is signed out right away and cannot sign in until enabled again
    @Transactional
    public RangerResponseDto setAccountEnabled(Long rangerId, boolean enabled) {
        Ranger ranger = getManagedRanger(rangerId);
        User account = requireAccount(ranger);
        if (account.isEnabled() != enabled) {
            account.setEnabled(enabled);
            account.revokeTokens();
        }
        return toResponses(List.of(ranger)).get(0);
    }

    @Transactional
    public RangerResponseDto removeAccount(Long rangerId) {
        Ranger ranger = getManagedRanger(rangerId);
        User account = requireAccount(ranger);
        ranger.setUser(null);
        rangerRepository.saveAndFlush(ranger);
        userRepository.delete(account);
        return toResponses(List.of(ranger)).get(0);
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

    // managers set availability and shifts; "on a report" only comes from taking an assignment
    private void applyManagerStatus(Ranger ranger, RangerStatus status) {
        rejectManualAssignmentStatus(status);
        if (status == ranger.getStatus()) {
            return;
        }
        if (assignmentService.isHandlingAnEvent(ranger)) {
            throw new ConflictException(ranger.getFullName() + " is handling a report. Reassign or close it first.");
        }
        if (status != RangerStatus.AVAILABLE) {
            assignmentService.withdrawPendingOffer(ranger, currentUserService.getRequiredUser(),
                    "Marked " + status.label() + " by the manager");
        }
        rangerStatusService.change(ranger, status, StatusSource.MANAGER);
    }

    private void rejectManualAssignmentStatus(RangerStatus status) {
        if (status == RangerStatus.ON_ASSIGNMENT) {
            throw new IllegalArgumentException("\"On a report\" is set automatically when a ranger takes an assignment");
        }
    }

    private User requireAccount(Ranger ranger) {
        if (!ranger.hasAppAccount()) {
            throw new IllegalArgumentException(ranger.getFullName() + " has no app account yet");
        }
        return ranger.getUser();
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
        for (EventAssignment assignment : assignmentRepository.findByRangerIdInAndStatusInOrderByOfferedAtDesc(rangerIds, AssignmentStatus.OPEN)) {
            Event event = assignment.getEvent();
            assignmentsByRanger
                    .computeIfAbsent(assignment.getRanger().getId(), id -> new ArrayList<>())
                    .add(new RangerAssignmentDto(assignment.getId(), assignment.getStatus(), event.getId(), event.getType(),
                            event.getPriority(), event.getStatus(), event.getDescription(), assignment.getOfferedAt()));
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
                ranger.getStatusChangedBy(),
                toAccountDto(ranger),
                assignments
        );
    }

    private RangerAccountDto toAccountDto(Ranger ranger) {
        User account = ranger.getUser();
        return account == null ? null : new RangerAccountDto(account.getEmail(), account.isEnabled(), ranger.getLastSeenAt());
    }
}
