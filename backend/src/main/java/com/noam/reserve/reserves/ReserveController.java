package com.noam.reserve.reserves;

import com.noam.reserve.reserves.dto.ReserveResponseDto;
import com.noam.reserve.reserves.dto.ReserveSuggestionDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reserves")
public class ReserveController {

    private final ReserveService reserveService;

    public ReserveController(ReserveService reserveService) {
        this.reserveService = reserveService;
    }

    @GetMapping
    public List<ReserveResponseDto> getAllReserves() {
        return reserveService.getAllReserves();
    }

    @GetMapping("/inactive-suggestions")
    public List<ReserveSuggestionDto> getInactiveReserveSuggestions() {
        return reserveService.getInactiveReserveSuggestions();
    }
}
