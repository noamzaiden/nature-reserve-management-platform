package com.noam.reserve.events;

import com.noam.reserve.AbstractHttpTest;
import com.noam.reserve.events.dto.TravelerEventReportRequestDto;
import com.noam.reserve.events.dto.TravelerReportReceiptDto;
import com.noam.reserve.events.dto.TravelerReportStatusRequestDto;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Travelers follow the reports they sent without an account, using the token from their receipt
class TravelerReportTrackingTests extends AbstractHttpTest {

    @Autowired
    private EventService eventService;

    @Autowired
    private ReserveRepository reserveRepository;

    @Autowired
    private UserRepository userRepository;

    private Reserve reserve;

    @BeforeEach
    void setUp() {
        // HTTP tests commit their data, so they share one reserve instead of using up others
        reserve = reserveRepository.findByNameIgnoreCase("Palmachim Beach Nature Reserve").orElseThrow();
        if (reserve.getManager() == null) {
            User manager = new User();
            manager.setName("Tracking Manager");
            manager.setEmail("tracking." + UUID.randomUUID().toString().substring(0, 8) + "@example.com");
            manager.setPasswordHash("not-used");
            manager.setRole(UserRole.MANAGER);
            reserve.setManager(userRepository.save(manager));
            reserve = reserveRepository.save(reserve);
        }
    }

    @Test
    void aReportComesWithAPrivateTrackingToken() {
        TravelerReportReceiptDto receipt = sendReport();

        assertNotNull(receipt.trackingToken());
        assertTrue(receipt.trackingToken().length() >= 32);
        assertEquals(EventStatus.OPEN, receipt.status());
    }

    @Test
    void theSenderCanCheckTheStatusWithTheirToken() {
        TravelerReportReceiptDto receipt = sendReport();

        assertEquals(EventStatus.OPEN, eventService.getTravelerReportStatuses(lookup(receipt.id(), receipt.trackingToken())).get(0).status());
    }

    @Test
    void aWrongTokenOrIdRevealsNothing() {
        TravelerReportReceiptDto receipt = sendReport();
        TravelerReportReceiptDto other = sendReport();

        assertTrue(eventService.getTravelerReportStatuses(lookup(receipt.id(), "not-the-token")).isEmpty());
        assertTrue(eventService.getTravelerReportStatuses(lookup(other.id(), receipt.trackingToken())).isEmpty());
    }

    @Test
    void theStatusEndpointIsPublicAndShowsNoStaffDetails() throws Exception {
        TravelerReportReceiptDto receipt = sendReport();
        String body = "{\"reports\":[{\"id\":" + receipt.id() + ",\"token\":\"" + receipt.trackingToken() + "\"}]}";

        HttpResponse<String> response = postJson("/api/public/reports/status", body);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"OPEN\""));
        assertFalse(response.body().contains("ranger"));
        assertFalse(response.body().contains("reporterName"));
    }

    // Helper methods
    private TravelerReportReceiptDto sendReport() {
        TravelerEventReportRequestDto request = new TravelerEventReportRequestDto();
        request.setReserveId(reserve.getId());
        request.setType(EventType.POLLUTION);
        request.setDescription("Plastic bags at the beach entrance");
        request.setReporterName("Noa");
        return eventService.createTravelerReport(request, null);
    }

    private TravelerReportStatusRequestDto lookup(Long id, String token) {
        TravelerReportStatusRequestDto.ReportReference reference = new TravelerReportStatusRequestDto.ReportReference();
        reference.setId(id);
        reference.setToken(token);
        TravelerReportStatusRequestDto request = new TravelerReportStatusRequestDto();
        request.setReports(List.of(reference));
        return request;
    }
}
