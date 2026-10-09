package com.adjectus.auditops.audit.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AuditorCompleteRequest(
    LocalDate date,
    String notes,
    String signOffCopyUrl,
    String varianceReportUrl) {
  public AuditorCompleteRequest(LocalDate date, String notes) {
    this(date, notes, null, null);
  }
}
