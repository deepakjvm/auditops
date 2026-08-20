package com.adjectus.silver.dto;

import java.time.LocalDate;

public record PendingAuditRequest(
    LocalDate scheduledDate) {
}
