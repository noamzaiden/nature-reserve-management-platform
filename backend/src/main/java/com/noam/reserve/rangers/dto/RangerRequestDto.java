package com.noam.reserve.rangers.dto;

import com.noam.reserve.rangers.RangerStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Used to add a ranger and to edit one; the reserve is only set when the ranger is added
public class RangerRequestDto {

    private Long reserveId;

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String fullName;

    @NotBlank(message = "Phone number is required")
    @Size(max = 30, message = "Phone number must not exceed 30 characters")
    private String phone;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;

    private RangerStatus status;

    // Getters and Setters
    public Long getReserveId() { return reserveId; }
    public void setReserveId(Long reserveId) { this.reserveId = reserveId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public RangerStatus getStatus() { return status; }
    public void setStatus(RangerStatus status) { this.status = status; }
}
