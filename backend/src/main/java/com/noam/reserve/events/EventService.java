package com.noam.reserve.events;

import com.noam.reserve.common.errors.ConflictException;
import com.noam.reserve.common.errors.NotFoundException;
import com.noam.reserve.events.dto.EventAssignmentRequestDto;
import com.noam.reserve.events.dto.EventHistoryEntryDto;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.events.dto.EventUpdateRequestDto;
import com.noam.reserve.events.dto.PublicEventDto;
import com.noam.reserve.events.dto.TravelerEventReportRequestDto;
import com.noam.reserve.events.mapper.EventMapper;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class EventService {

    private static final int MAX_CLOSED_HISTORY_DAYS = 365;

    private final EventRepository eventRepository;
    private final ReserveRepository reserveRepository;
    private final RangerRepository rangerRepository;
    private final EventMapper eventMapper;
    private final EventLogRepository eventLogRepository;
    private final CurrentUserService currentUserService;
    private final TravelerMediaStorageService travelerMediaStorageService;

    public EventService(EventRepository eventRepository, ReserveRepository reserveRepository, RangerRepository rangerRepository,
                        EventMapper eventMapper, EventLogRepository eventLogRepository,
                        CurrentUserService currentUserService,
                        TravelerMediaStorageService travelerMediaStorageService) {
        this.eventRepository = eventRepository;
        this.reserveRepository = reserveRepository;
        this.rangerRepository = rangerRepository;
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
    public List<PublicEventDto> getAllPublishedForTravelers() {
        return eventRepository.findPublishedOpenForActiveReserves(EventStatus.CLOSED).stream()
                .map(eventMapper::toPublicDto)
                .toList();
    }

    @Transactional
    public PublicEventDto createTravelerReport(TravelerEventReportRequestDto requestDto, List<MultipartFile> attachments) {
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
        event.setLatitude(latitude);
        event.setLongitude(longitude);

        for (EventMedia mediaItem : travelerMediaStorageService.store(attachments)) {
            event.addMedia(mediaItem);
        }

        Event savedEvent = eventRepository.save(event);
        createLog(savedEvent, "TRAVELER_REPORT_CREATED", requestDto.getDescription(), null);
        return eventMapper.toPublicDto(savedEvent);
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
        syncAssignedRanger(event, previous);
        Event saved = eventRepository.save(event);
        createLog(saved, "STATUS_UPDATED", previous.name() + " to " + status.name(), currentUserEntity());
        return eventMapper.toDto(saved);
    }

    // putting a ranger on an event starts work on it; the previous ranger is released
    @Transactional
    public EventResponseDto assignRanger(Long id, EventAssignmentRequestDto request) {
        Event event = findAccessibleEvent(id);
        Ranger previous = event.getAssignedRanger();
        User actor = currentUserEntity();

        if (request.getRangerId() == null) {
            if (previous == null) {
                return eventMapper.toDto(event);
            }
            event.setAssignedRanger(null);
            releaseRanger(previous, event.getId());
            createLog(event, "RANGER_UNASSIGNED", previous.getFullName(), actor);
            return eventMapper.toDto(eventRepository.saveAndFlush(event));
        }

        if (event.getStatus() == EventStatus.CLOSED) {
            throw new IllegalArgumentException("Closed events cannot be assigned. Reopen the event first.");
        }
        Ranger ranger = rangerRepository.findWithReserveById(request.getRangerId())
                .orElseThrow(() -> new NotFoundException("Ranger not found: " + request.getRangerId()));
        if (!ranger.getReserve().getId().equals(event.getReserve().getId())) {
            throw new IllegalArgumentException("This ranger works in a different reserve");
        }
        if (previous != null && previous.getId().equals(ranger.getId())) {
            return eventMapper.toDto(event);
        }
        if (ranger.getStatus() == RangerStatus.OFF_DUTY) {
            throw new ConflictException(ranger.getFullName() + " is off duty. Change their status before assigning them.");
        }

        event.setAssignedRanger(ranger);
        ranger.changeStatus(RangerStatus.ON_ASSIGNMENT);
        if (previous != null) {
            releaseRanger(previous, event.getId());
        }
        createLog(event, "RANGER_ASSIGNED", ranger.getFullName(), actor);
        if (event.getStatus() == EventStatus.OPEN) {
            event.setStatus(EventStatus.IN_PROGRESS);
            createLog(event, "STATUS_UPDATED", "OPEN to IN_PROGRESS", actor);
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
                        log.getPerformedBy() == null ? null : log.getPerformedBy().getName(),
                        log.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        Event event = findAccessibleEvent(id);
        if (event.getAssignedRanger() != null) {
            releaseRanger(event.getAssignedRanger(), event.getId());
        }
        eventRepository.delete(event);
    }

    // closing frees the ranger; reopening puts them back on the event unless they went off duty
    private void syncAssignedRanger(Event event, EventStatus previousStatus) {
        Ranger ranger = event.getAssignedRanger();
        if (ranger == null) {
            return;
        }
        if (event.getStatus() == EventStatus.CLOSED) {
            releaseRanger(ranger, event.getId());
        } else if (previousStatus == EventStatus.CLOSED && ranger.getStatus() != RangerStatus.OFF_DUTY) {
            ranger.changeStatus(RangerStatus.ON_ASSIGNMENT);
        }
    }

    // only a ranger whose status came from assignments, with no other open event, becomes available
    private void releaseRanger(Ranger ranger, Long eventId) {
        if (ranger.getStatus() != RangerStatus.ON_ASSIGNMENT) {
            return;
        }
        if (!eventRepository.existsByAssignedRangerIdAndStatusNotAndIdNot(ranger.getId(), EventStatus.CLOSED, eventId)) {
            ranger.changeStatus(RangerStatus.AVAILABLE);
        }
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
