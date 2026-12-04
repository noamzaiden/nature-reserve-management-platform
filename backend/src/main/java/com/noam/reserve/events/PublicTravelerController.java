package com.noam.reserve.events;

import com.noam.reserve.events.dto.PublicEventDto;
import com.noam.reserve.events.dto.TravelerEventReportRequestDto;
import com.noam.reserve.events.dto.TravelerFeedDto;
import com.noam.reserve.events.dto.TravelerReportReceiptDto;
import com.noam.reserve.events.dto.TravelerReportStatusDto;
import com.noam.reserve.events.dto.TravelerReportStatusRequestDto;
import com.noam.reserve.reserves.ReservePoiService;
import com.noam.reserve.reserves.dto.ReservePoiResponseDto;
import com.noam.reserve.reserves.ReserveService;
import com.noam.reserve.reserves.dto.ReserveResponseDto;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/public")
@Validated
public class PublicTravelerController {

    private static final long MEDIA_CACHE_DAYS = 365;

    private final EventService eventService;
    private final ReservePoiService reservePoiService;
    private final ReserveService reserveService;
    private final TravelerMediaStorageService travelerMediaStorageService;
    private final TravelerFeedService travelerFeedService;

    public PublicTravelerController(EventService eventService,
                                    ReservePoiService reservePoiService,
                                    ReserveService reserveService,
                                    TravelerMediaStorageService travelerMediaStorageService,
                                    TravelerFeedService travelerFeedService) {
        this.eventService = eventService;
        this.reservePoiService = reservePoiService;
        this.reserveService = reserveService;
        this.travelerMediaStorageService = travelerMediaStorageService;
        this.travelerFeedService = travelerFeedService;
    }

    // clients send the last ETag back and get 304 Not Modified when nothing changed
    @GetMapping("/feed")
    public ResponseEntity<TravelerFeedDto> getFeed() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .body(travelerFeedService.getFeed());
    }

    @GetMapping("/reserves")
    public List<ReserveResponseDto> getPublicReserves() {
        return reserveService.getPublicReserves();
    }

    @GetMapping("/events")
    public List<PublicEventDto> getPublishedEvents(@RequestParam Long reserveId) {
        return eventService.getPublishedForTravelers(reserveId);
    }

    @GetMapping("/reserves/{reserveId}/pois")
    public List<ReservePoiResponseDto> getReservePois(@PathVariable Long reserveId) {
        return reservePoiService.getPublicReservePois(reserveId);
    }

    @PostMapping(value = "/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TravelerReportReceiptDto> submitTravelerReport(
            @Valid @ModelAttribute TravelerEventReportRequestDto request,
            @RequestPart(name = "attachments", required = false) List<MultipartFile> attachments
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createTravelerReport(request, attachments));
    }

    // a traveler checks the reports they sent from this device, using the tokens they received
    @PostMapping("/reports/status")
    public List<TravelerReportStatusDto> getReportStatuses(@Valid @RequestBody TravelerReportStatusRequestDto request) {
        return eventService.getTravelerReportStatuses(request);
    }

    // stored names are random UUIDs, so a file never changes and can be cached for a long time
    @GetMapping("/media/{fileName:.+}")
    public ResponseEntity<Resource> getMedia(@PathVariable String fileName) {
        Resource resource = travelerMediaStorageService.loadAsResource(fileName);
        MediaType contentType = MediaTypeFactory.getMediaType(resource).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(contentType)
                .cacheControl(CacheControl.maxAge(MEDIA_CACHE_DAYS, TimeUnit.DAYS).cachePublic().immutable())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
}
