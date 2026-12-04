package com.noam.reserve.events;

import com.noam.reserve.assignments.AssignmentService;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventHistoryEntryDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.events.dto.EventUpdateRequestDto;
import com.noam.reserve.events.dto.PublicEventDto;
import com.noam.reserve.events.dto.TravelerEventReportRequestDto;
import com.noam.reserve.events.dto.TravelerReportReceiptDto;
import com.noam.reserve.events.dto.TravelerReportStatusDto;
import com.noam.reserve.events.dto.TravelerReportStatusRequestDto;
import com.noam.reserve.events.mapper.EventMapper;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EventService {

    private static final int MAX_CLOSED_HISTORY_DAYS = 365;
    private static final int RESOLVED_VISIBLE_HOURS = 24;
    private static final int TRACKING_TOKEN_BYTES = 24;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EventRepository eventRepository;
    private final ReserveRepository reserveRepository;
    private final AssignmentService assignmentService;
    private final EventMapper eventMapper;
    private final EventLogRepository eventLogRepository;
    private final CurrentUserService currentUserService;
    private final TravelerMediaStorageService travelerMediaStorageService;

    public EventService(EventRepository eventRepository, ReserveRepository reserveRepository, AssignmentService assignmentService,
                        EventMapper eventMapper, EventLogRepository eventLogRepository,
                        CurrentUserService currentUserService,
                        TravelerMediaStorageService travelerMediaStorageService) {
        this.eventRepository = eventRepository;
        this.reserveRepository = reserveRepository;
        this.assignmentService = assignmentService;
        this.eventMapper = eventMapper;
        this.eventLogRepository = eventLogRepository;
        this.currentUserService = currentUserService;
        this.travelerMediaStorageService = travelerMediaStorageService;
    }

    @Transactional
    public EventResponseDto create(EventRequestDto requestDto) {
        Reserve reserve = reserveRepository.findById(requestDto.getReserveId())
                .orElseThrow(() -> new NotFoundException("Reserve not found with id: " + requestDto.getReserveId()));

        validateManagerOf(reserve);
        validateCoordinatesInsideReserve(reserve, requestDto.getLatitude(), requestDto.getLongitude());

        Event event = eventMapper.toEntity(requestDto);
        event.setReserve(reserve);
        event.setOrigin(EventOrigin.MANAGER);
        event.setPublishedToTravelers(Boolean.TRUE.equals(requestDto.getPublishedToTravelers()));

        Event savedEvent = eventRepository.save(event);
        createLog(savedEvent, "EVENT_CREATED", requestDto.getDescription(), currentUserEntity());
        return eventMapper.toDto(savedEvent);
    }

    @Transactional(readOnly = true)
    public EventResponseDto getById(Long id) {
        return eventMapper.toDto(findAccessibleEvent(id));
    }

    @Transactional(readOnly = true)
    public List<EventResponseDto> getRecentForCurrentManager(int closedWithinDays) {
        User currentUser = currentUserService.getRequiredUser();
        int days = Math.max(0, Math.min(closedWithinDays, MAX_CLOSED_HISTORY_DAYS));
        Instant closedSince = Instant.now().minus(days, ChronoUnit.DAYS);
        return eventRepository.findRecentForManager(currentUser.getId(), EventStatus.CLOSED, closedSince).stream()
                .map(eventMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EventResponseDto> getByReserveId(Long reserveId) {
        validateReserveAccess(reserveId);
        return eventRepository.findByReserveId(reserveId).stream()
                .map(eventMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicEventDto> getPublishedForTravelers(Long reserveId) {
        Reserve reserve = reserveRepository.findById(reserveId)
                .orElseThrow(() -> new NotFoundException("Reserve not found with id: " + reserveId));
        if (reserve.getManager() == null) {
            return List.of();
        }
        return eventRepository.findByReserveIdAndPublishedToTravelersTrueAndStatusNot(reserveId, EventStatus.CLOSED).stream()
                .map(eventMapper::toPublicDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicEventDto> getRecentlyResolvedForTravelers() {
        Instant since = Instant.now().minus(RESOLVED_VISIBLE_HOURS, ChronoUnit.HOURS);
        return eventRepository.findRecentlyResolvedForTravelers(EventStatus.CLOSED, since).stream()
                .map(eventMapper::toPublicDto)
                .toList();
    }

    // only reports whose id and token both match are returned
    @Transactional(readOnly = true)
    public List<TravelerReportStatusDto> getTravelerReportStatuses(TravelerReportStatusRequestDto request) {
        Map<String, Long> idsByToken = request.getReports().stream()
                .collect(Collectors.toMap(TravelerReportStatusRequestDto.ReportReference::getToken,
                        TravelerReportStatusRequestDto.ReportReference::getId, (first, second) -> first));
        return eventRepository.findByTrackingTokenIn(idsByToken.keySet()).stream()
                .filter(event -> event.getId().equals(idsByToken.get(event.getTrackingToken())))
                .map(event -> new TravelerReportStatusDto(event.getId(), event.getType(), event.getStatus(),
                        event.getUpdatedAt() == null ? event.getCreatedAt() : event.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicEventDto> getAllPublishedForTravelers() {
        return eventRepository.findPublishedOpenForActiveReserves(EventStatus.CLOSED).stream()
                .map(eventMapper::toPublicDto)
                .toList();
    }

    @Transactional
    public TravelerReportReceiptDto createTravelerReport(TravelerEventReportRequestDto requestDto, List<MultipartFile> attachments) {
        Reserve reserve = reserveRepository.findById(requestDto.getReserveId())
                .orElseThrow(() -> new NotFoundException("Reserve not found with id: " + requestDto.getReserveId()));
        if (reserve.getManager() == null) {
            throw new IllegalArgumentException("Traveler reports can only be submitted for active reserves");
        }

        Double latitude = requestDto.getLatitude();
        Double longitude = requestDto.getLongitude();
        if (latitude == null || longitude == null) {
            latitude = (reserve.getArea().getMinLatitude() + reserve.getArea().getMaxLatitude()) / 2;
            longitude = (reserve.getArea().getMinLongitude() + reserve.getArea().getMaxLongitude()) / 2;
        } else {
            validateCoordinatesInsideReserve(reserve, latitude, longitude);
        }

        Event event = new Event();
        event.setReserve(reserve);
        event.setPriority(EventPriority.LOW);
        event.setStatus(EventStatus.OPEN);
        event.setType(requestDto.getType());
        event.setOrigin(EventOrigin.TRAVELER_REPORT);
        event.setDescription(requestDto.getDescription());
        event.setReporterName(requestDto.getReporterName());
        event.setPublishedToTravelers(false);
        event.setTrackingToken(newTrackingToken());
        event.setLatitude(latitude);
        event.setLongitude(longitude);

        for (EventMedia mediaItem : travelerMediaStorageService.store(attachments)) {
            event.addMedia(mediaItem);
        }

        Event savedEvent = eventRepository.save(event);
        createLog(savedEvent, "TRAVELER_REPORT_CREATED", requestDto.getDescription(), null);
        return new TravelerReportReceiptDto(savedEvent.getId(), savedEvent.getTrackingToken(), savedEvent.getType(),
                savedEvent.getStatus(), savedEvent.getCreatedAt());
    }

    @Transactional
    public EventResponseDto updateStatus(Long id, EventStatus status) {
        Event event = findAccessibleEvent(id);
        EventStatus previous = event.getStatus();
        if (previous == status) {
            return eventMapper.toDto(event);
        }

        event.setStatus(status);
        event.setClosedAt(status == EventStatus.CLOSED ? Instant.now() : null);
        assignmentService.onEventStatusChanged(event, previous, currentUserEntity());
        Event saved = eventRepository.save(event);
        createLog(saved, "STATUS_UPDATED", previous.name() + " to " + status.name(), currentUserEntity());
        return eventMapper.toDto(saved);
    }

    // sends a ranger to the event, replacing anyone sent before; a null ranger cancels the assignment
    @Transactional
    public EventResponseDto assignRanger(Long id, EventAssignmentRequestDto request) {
        Event event = findAccessibleEvent(id);
        User manager = currentUserEntity();
        if (request.getRangerId() == null) {
            assignmentService.cancelCurrent(event, manager);
        } else {
            assignmentService.offer(event, request.getRangerId(), request.getInstructions(), manager);
        }
        // flushed first, so the response carries the new update time
        return eventMapper.toDto(eventRepository.saveAndFlush(event));
    }

    @Transactional
    public EventResponseDto updatePriority(Long id, EventPriority priority) {
        Event event = findAccessibleEvent(id);
        EventPriority previous = event.getPriority();
        if (previous == priority) {
            return eventMapper.toDto(event);
        }

        event.setPriority(priority);
        Event saved = eventRepository.save(event);
        createLog(saved, "PRIORITY_UPDATED", previous.name() + " to " + priority.name(), currentUserEntity());
        return eventMapper.toDto(saved);
    }

    @Transactional
    public EventResponseDto updatePublishState(Long id, boolean published) {
        Event event = findAccessibleEvent(id);
        if (event.isPublishedToTravelers() == published) {
            return eventMapper.toDto(event);
        }

        event.setPublishedToTravelers(published);
        Event saved = eventRepository.save(event);
        createLog(saved, "PUBLISH_STATE_UPDATED", published ? "Published to travelers" : "Hidden from travelers",
                currentUserEntity());
        return eventMapper.toDto(saved);
    }

    // lets a manager correct a report, for example before publishing it to travelers
    @Transactional
    public EventResponseDto updateDetails(Long id, EventUpdateRequestDto request) {
        Event event = findAccessibleEvent(id);
        List<String> changes = new ArrayList<>();

        if (request.getType() != null && request.getType() != event.getType()) {
            changes.add("type " + event.getType().name() + " to " + request.getType().name());
            event.setType(request.getType());
        }
        if (request.getDescription() != null && !request.getDescription().trim().equals(nullToEmpty(event.getDescription()))) {
            changes.add("description");
            event.setDescription(request.getDescription().trim());
        }
        if (request.getLatitude() != null || request.getLongitude() != null) {
            if (request.getLatitude() == null || request.getLongitude() == null) {
                throw new IllegalArgumentException("Latitude and longitude must be updated together");
            }
            validateCoordinatesInsideReserve(event.getReserve(), request.getLatitude(), request.getLongitude());
            if (!request.getLatitude().equals(event.getLatitude()) || !request.getLongitude().equals(event.getLongitude())) {
                changes.add("location");
                event.setLatitude(request.getLatitude());
                event.setLongitude(request.getLongitude());
            }
        }

        if (changes.isEmpty()) {
            return eventMapper.toDto(event);
        }
        Event saved = eventRepository.save(event);
        createLog(saved, "DETAILS_UPDATED", "Changed " + String.join(", ", changes), currentUserEntity());
        return eventMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<EventHistoryEntryDto> getHistory(Long id) {
        findAccessibleEvent(id);
        return eventLogRepository.findByEventIdOrderByCreatedAtDescIdDesc(id).stream()
                .map(log -> new EventHistoryEntryDto(
                        log.getId(),
                        log.getAction(),
                        log.getNote(),
                        log.getPerformedByName(),
                        log.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        Event event = findAccessibleEvent(id);
        assignmentService.onEventDeleted(event);
        eventRepository.delete(event);
    }

    private String newTrackingToken() {
        byte[] bytes = new byte[TRACKING_TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private Event findAccessibleEvent(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event not found with id: " + id));
        validateManagerOf(event.getReserve());
        return event;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void validateCoordinatesInsideReserve(Reserve reserve, Double lat, Double lon) {
        if (!reserve.getArea().contains(lat, lon)) {
            throw new IllegalArgumentException("Event location is outside reserve boundaries");
        }
    }

    private void createLog(Event event, String action, String note, User actor) {
        eventLogRepository.save(new EventLog(event, action, note, actor));
    }

    private User currentUserEntity() {
        return currentUserService.getRequiredUser();
    }

    private void validateReserveAccess(Long reserveId) {
        Reserve reserve = reserveRepository.findById(reserveId)
                .orElseThrow(() -> new NotFoundException("Reserve not found with id: " + reserveId));
        validateManagerOf(reserve);
    }

    private void validateManagerOf(Reserve reserve) {
        User currentUser = currentUserService.getRequiredUser();
        if (reserve.getManager() == null || !reserve.getManager().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("No access to requested reserve");
        }
    }
}
