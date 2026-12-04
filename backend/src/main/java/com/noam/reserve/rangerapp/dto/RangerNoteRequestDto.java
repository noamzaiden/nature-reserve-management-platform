package com.noam.reserve.rangerapp.dto;

import jakarta.validation.constraints.Size;

// A decline or hand-back reason, or a completion note
public class RangerNoteRequestDto {

    @Size(max = 500, message = "Keep the note under 500 characters")
    private String note;

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
