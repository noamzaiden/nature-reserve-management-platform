package com.noam.reserve.admin.dto;

public record AdminAssignReserveDto(
        Long managerUserId,
        Long reserveRequestId
) {
}
