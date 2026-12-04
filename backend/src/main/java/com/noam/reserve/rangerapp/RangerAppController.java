package com.noam.reserve.rangerapp;

import com.noam.reserve.rangerapp.dto.RangerAvailabilityRequestDto;
import com.noam.reserve.rangerapp.dto.RangerMeDto;
import com.noam.reserve.rangerapp.dto.RangerNoteRequestDto;
import com.noam.reserve.rangerapp.dto.RangerTaskDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The mobile app's API for signed-in rangers; every call acts on the ranger's own data only
@RestController
@RequestMapping("/api/ranger")
public class RangerAppController {

    private final RangerAppService rangerAppService;

    public RangerAppController(RangerAppService rangerAppService) {
        this.rangerAppService = rangerAppService;
    }

    @GetMapping("/me")
    public RangerMeDto getMe() {
        return rangerAppService.getMe();
    }

    @PostMapping("/me/shift/start")
    public RangerMeDto startShift() {
        return rangerAppService.startShift();
    }

    @PostMapping("/me/shift/end")
    public RangerMeDto endShift() {
        return rangerAppService.endShift();
    }

    @PutMapping("/me/availability")
    public RangerMeDto setAvailability(@Valid @RequestBody RangerAvailabilityRequestDto request) {
        return rangerAppService.setAvailability(request.getAvailable());
    }

    @GetMapping("/assignments")
    public List<RangerTaskDto> getMyAssignments() {
        return rangerAppService.getMyAssignments();
    }

    @PostMapping("/assignments/{id}/accept")
    public RangerMeDto accept(@PathVariable Long id) {
        return rangerAppService.accept(id);
    }

    @PostMapping("/assignments/{id}/decline")
    public RangerMeDto decline(@PathVariable Long id, @Valid @RequestBody RangerNoteRequestDto request) {
        return rangerAppService.decline(id, request.getNote());
    }

    @PostMapping("/assignments/{id}/complete")
    public RangerMeDto complete(@PathVariable Long id, @Valid @RequestBody(required = false) RangerNoteRequestDto request) {
        return rangerAppService.complete(id, request == null ? null : request.getNote());
    }

    @PostMapping("/assignments/{id}/release")
    public RangerMeDto release(@PathVariable Long id, @Valid @RequestBody RangerNoteRequestDto request) {
        return rangerAppService.release(id, request.getNote());
    }
}
