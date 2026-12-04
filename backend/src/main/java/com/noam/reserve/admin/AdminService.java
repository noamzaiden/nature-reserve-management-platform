package com.noam.reserve.admin;

import com.noam.reserve.admin.dto.AdminAssignReserveDto;
import com.noam.reserve.admin.dto.AdminReserveDetailDto;
import com.noam.reserve.admin.dto.AdminReserveSummaryDto;
import com.noam.reserve.admin.dto.UserSummaryDto;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventRepository;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.ReserveEventCounts;
import com.noam.reserve.events.mapper.EventMapper;
import com.noam.reserve.requests.ReserveCreationRequest;
import com.noam.reserve.requests.ReserveCreationRequestRepository;
import com.noam.reserve.requests.ReserveRequestStatus;
import com.noam.reserve.requests.dto.ReserveCreationRequestResponseDto;
import com.noam.reserve.reserves.Area;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.reserves.dto.AreaDto;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final CurrentUserService currentUserService;
    private final ReserveRepository reserveRepository;
    private final EventRepository eventRepository;
    private final EventMapper eventMapper;
    private final UserRepository userRepository;
    private final ReserveCreationRequestRepository reserveCreationRequestRepository;

    public AdminService(
            CurrentUserService currentUserService,
            ReserveRepository reserveRepository,
            EventRepository eventRepository,
            EventMapper eventMapper,
            UserRepository userRepository,
            ReserveCreationRequestRepository reserveCreationRequestRepository
    ) {
        this.currentUserService = currentUserService;
        this.reserveRepository = reserveRepository;
        this.eventRepository = eventRepository;
        this.eventMapper = eventMapper;
        this.userRepository = userRepository;
        this.reserveCreationRequestRepository = reserveCreationRequestRepository;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> getManagerUsers() {
        currentUserService.getRequiredAdmin();
        return userRepository.findByRoleOrderByNameAsc(UserRole.MANAGER).stream()
                .map(user -> new UserSummaryDto(user.getId(), user.getName(), user.getEmail(), user.getRole().name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReserveCreationRequestResponseDto> getReserveRequests() {
        currentUserService.getRequiredAdmin();
        return reserveCreationRequestRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toRequestResponse)
                .toList();
    }

    @Transactional
    public ReserveCreationRequestResponseDto updateReserveRequestStatus(Long requestId, ReserveRequestStatus status) {
        currentUserService.getRequiredAdmin();
        ReserveCreationRequest request = reserveCreationRequestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Reserve request not found: " + requestId));
        request.setStatus(status);
        request.setResolvedAt(status == ReserveRequestStatus.OPEN ? null : Instant.now());
        return toRequestResponse(reserveCreationRequestRepository.save(request));
    }

    @Transactional(readOnly = true)
    public List<AdminReserveSummaryDto> getReserveSummaries(String search, Long managerUserId, String region, Boolean hasOpenEvents, Boolean active) {
        currentUserService.getRequiredAdmin();

        Map<Long, ReserveEventCounts> countsByReserveId = loadEventCounts();

        return reserveRepository.findAllByOrderByNameAsc().stream()
                .map(reserve -> toReserveSummary(reserve, countsByReserveId.get(reserve.getId())))
                .filter(summary -> matchesSummary(summary, search, managerUserId, region, hasOpenEvents, active))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminReserveDetailDto getReserveDetail(Long reserveId) {
        currentUserService.getRequiredAdmin();
        Reserve reserve = reserveRepository.findById(reserveId)
                .orElseThrow(() -> new NotFoundException("Reserve not found: " + reserveId));
        List<Event> reserveEvents = eventRepository.findByReserveId(reserveId);
        User manager = reserve.getManager();
        return new AdminReserveDetailDto(
                reserve.getId(),
                reserve.getName(),
                reserve.getDisplayName(),
                reserve.getRegion(),
                toAreaDto(reserve.getArea()),
                manager == null ? null : manager.getId(),
                manager == null ? null : manager.getName(),
                manager == null ? null : manager.getEmail(),
                reserve.getCenterLatitude(),
                reserve.getCenterLongitude(),
                manager != null,
                reserve.getCreatedAt(),
                reserveEvents.stream().map(eventMapper::toDto).toList()
        );
    }

    @Transactional
    public AdminReserveSummaryDto assignReserve(Long reserveId, AdminAssignReserveDto request) {
        currentUserService.getRequiredAdmin();
        Reserve reserve = reserveRepository.findById(reserveId)
                .orElseThrow(() -> new NotFoundException("Reserve not found: " + reserveId));

        if (request.managerUserId() == null) {
            reserve.setManager(null);
        } else {
            reserve.setManager(loadManager(request.managerUserId()));
        }

        Reserve savedReserve = reserveRepository.save(reserve);
        resolveRequestIfPresent(request.reserveRequestId(), savedReserve.getManager() == null ? ReserveRequestStatus.OPEN : ReserveRequestStatus.APPROVED);
        return toReserveSummary(savedReserve, loadEventCounts().get(savedReserve.getId()));
    }

    private boolean matchesSummary(AdminReserveSummaryDto summary, String search, Long managerUserId, String region, Boolean hasOpenEvents, Boolean active) {
        String managerName = summary.managerName() == null ? "" : summary.managerName();
        String managerEmail = summary.managerEmail() == null ? "" : summary.managerEmail();

        boolean matchesSearch = search == null || search.isBlank()
                || summary.name().toLowerCase().contains(search.toLowerCase())
                || summary.displayName().toLowerCase().contains(search.toLowerCase())
                || managerName.toLowerCase().contains(search.toLowerCase())
                || managerEmail.toLowerCase().contains(search.toLowerCase());
        boolean matchesManager = managerUserId == null || (summary.managerUserId() != null && summary.managerUserId().equals(managerUserId));
        boolean matchesRegion = region == null || region.isBlank() || summary.region().equalsIgnoreCase(region);
        boolean matchesOpenEvents = hasOpenEvents == null || (hasOpenEvents ? summary.openEvents() > 0 : summary.openEvents() == 0);
        boolean matchesActive = active == null || summary.active() == active;
        return matchesSearch && matchesManager && matchesRegion && matchesOpenEvents && matchesActive;
    }

    private AdminReserveSummaryDto toReserveSummary(Reserve reserve, ReserveEventCounts counts) {
        User manager = reserve.getManager();
        long totalEvents = counts == null ? 0L : counts.getTotalEvents();
        long openEvents = counts == null || counts.getOpenEvents() == null ? 0L : counts.getOpenEvents();

        return new AdminReserveSummaryDto(
                reserve.getId(),
                reserve.getName(),
                reserve.getDisplayName() == null ? reserve.getName() : reserve.getDisplayName(),
                reserve.getRegion(),
                toAreaDto(reserve.getArea()),
                manager == null ? null : manager.getId(),
                manager == null ? null : manager.getName(),
                manager == null ? null : manager.getEmail(),
                reserve.getCenterLatitude(),
                reserve.getCenterLongitude(),
                manager != null,
                totalEvents,
                openEvents,
                reserve.getCreatedAt()
        );
    }

    private Map<Long, ReserveEventCounts> loadEventCounts() {
        Map<Long, ReserveEventCounts> countsByReserveId = new HashMap<>();
        for (ReserveEventCounts counts : eventRepository.countEventsByReserve(EventStatus.CLOSED)) {
            countsByReserveId.put(counts.getReserveId(), counts);
        }
        return countsByReserveId;
    }

    private AreaDto toAreaDto(Area area) {
        return new AreaDto(area.getMinLatitude(), area.getMaxLatitude(), area.getMinLongitude(), area.getMaxLongitude());
    }

    private ReserveCreationRequestResponseDto toRequestResponse(ReserveCreationRequest request) {
        return new ReserveCreationRequestResponseDto(
                request.getId(),
                request.getRequestedReserveName(),
                request.getRequestMessage(),
                request.getStatus().name(),
                request.getRequestedBy().getId(),
                request.getRequestedBy().getName(),
                request.getRequestedBy().getEmail(),
                request.getCreatedAt(),
                request.getResolvedAt()
        );
    }

    private User loadManager(Long managerUserId) {
        User manager = userRepository.findById(managerUserId)
                .orElseThrow(() -> new NotFoundException("Manager user not found: " + managerUserId));
        if (manager.getRole() != UserRole.MANAGER) {
            throw new IllegalArgumentException("Reserves can only be assigned to manager users");
        }
        return manager;
    }

    private void resolveRequestIfPresent(Long reserveRequestId, ReserveRequestStatus status) {
        if (reserveRequestId == null) {
            return;
        }

        ReserveCreationRequest reserveRequest = reserveCreationRequestRepository.findById(reserveRequestId)
                .orElseThrow(() -> new NotFoundException("Reserve request not found: " + reserveRequestId));
        reserveRequest.setStatus(status);
        reserveRequest.setResolvedAt(status == ReserveRequestStatus.OPEN ? null : Instant.now());
        reserveCreationRequestRepository.save(reserveRequest);
    }

}
