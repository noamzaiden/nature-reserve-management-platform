package com.noam.reserve.events.dto;

import jakarta.validation.constraints.Size;

// The ranger to send to an event, or null to cancel the current assignment
public class EventAssignmentRequestDto {

    private Long rangerId;

    @Size(max = 500, message = "Instructions must not exceed 500 characters")
    private String instructions;

    // Getters and Setters
    public Long getRangerId() { return rangerId; }
    public void setRangerId(Long rangerId) { this.rangerId = rangerId; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
}
