package com.adjectus.silver.dto;

import java.util.List;

public record PendingAuditRequest(
    List<Long> internalEmployeeIds,
    Long vendorId) {
}
