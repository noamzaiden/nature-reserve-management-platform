package com.noam.reserve.rangers;

import com.noam.reserve.rangers.dto.RangerAccountRequestDto;
import com.noam.reserve.rangers.dto.RangerRequestDto;
import com.noam.reserve.rangers.dto.RangerResponseDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rangers")
public class RangerController {

    private final RangerService rangerService;

    public RangerController(RangerService rangerService) {
        this.rangerService = rangerService;
    }

    @GetMapping
    public List<RangerResponseDto> getRangers(@RequestParam(required = false) Long reserveId) {
        return rangerService.getMyRangers(reserveId);
    }

    @PostMapping
    public ResponseEntity<RangerResponseDto> createRanger(@Valid @RequestBody RangerRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rangerService.create(request));
    }

    @PutMapping("/{id}")
    public RangerResponseDto updateRanger(@PathVariable Long id, @Valid @RequestBody RangerRequestDto request) {
        return rangerService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public RangerResponseDto updateRangerStatus(@PathVariable Long id, @RequestParam RangerStatus status) {
        return rangerService.updateStatus(id, status);
    }

    @PutMapping("/{id}/account")
    public RangerResponseDto saveRangerAccount(@PathVariable Long id, @Valid @RequestBody RangerAccountRequestDto request) {
        return rangerService.saveAccount(id, request);
    }

    @PatchMapping("/{id}/account")
    public RangerResponseDto setRangerAccountEnabled(@PathVariable Long id, @RequestParam boolean enabled) {
        return rangerService.setAccountEnabled(id, enabled);
    }

    @DeleteMapping("/{id}/account")
    public RangerResponseDto removeRangerAccount(@PathVariable Long id) {
        return rangerService.removeAccount(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRanger(@PathVariable Long id) {
        rangerService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
