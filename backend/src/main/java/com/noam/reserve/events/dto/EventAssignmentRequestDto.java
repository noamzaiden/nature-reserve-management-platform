package com.noam.reserve.events.dto;

// The ranger to put on an event, or null to remove the current one
public class EventAssignmentRequestDto {

    private Long rangerId;

    public Long getRangerId() { return rangerId; }
    public void setRangerId(Long rangerId) { this.rangerId = rangerId; }
}
