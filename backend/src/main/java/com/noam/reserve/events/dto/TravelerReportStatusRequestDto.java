package com.noam.reserve.events.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class TravelerReportStatusRequestDto {

    @NotNull(message = "List the reports to check")
    @Size(max = 50, message = "Check up to 50 reports at a time")
    @Valid
    private List<ReportReference> reports;

    public List<ReportReference> getReports() { return reports; }
    public void setReports(List<ReportReference> reports) { this.reports = reports; }

    public static class ReportReference {

        @NotNull
        private Long id;

        @NotNull
        @Size(max = 64)
        private String token;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
    }
}
