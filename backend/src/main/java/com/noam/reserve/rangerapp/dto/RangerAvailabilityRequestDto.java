package com.noam.reserve.rangerapp.dto;

import jakarta.validation.constraints.NotNull;

public class RangerAvailabilityRequestDto {

    @NotNull(message = "Say whether you are available")
    private Boolean available;

    public Boolean getAvailable() { return available; }
    public void setAvailable(Boolean available) { this.available = available; }
}
