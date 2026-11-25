package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;

public record AuditorCompleteRequest(
    LocalDate date,
    String notes,
    String signOffCopyUrl,
    String varianceReportUrl,
    Integer physicalStockQty,
    Double physicalStockValue) {
  public AuditorCompleteRequest(LocalDate date, String notes) {
    this(date, notes, null, null, null, null);
  }

  public AuditorCompleteRequest(LocalDate date, String notes, String signOffCopyUrl, String varianceReportUrl) {
    this(date, notes, signOffCopyUrl, varianceReportUrl, null, null);
  }

  public AuditorCompleteRequest(LocalDate date, String notes, Integer physicalStockQty, Double physicalStockValue) {
    this(date, notes, null, null, physicalStockQty, physicalStockValue);
  }
}
