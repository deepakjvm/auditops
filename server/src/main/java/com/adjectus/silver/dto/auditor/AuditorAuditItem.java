package com.adjectus.silver.dto.auditor;

import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.adjectus.silver.dto.billing.BillingSummary;

public record AuditorAuditItem(
    Long id,
    String status,
    Integer stockQty,
    Integer stockValue,
    LocalDate scheduledDate,
    LocalDateTime scheduledAt,
    LocalDateTime assignedAt,
    Store store,
    Vendor vendor,
    PmSummary projectManager,
    String proformaNumber,
    List<CoAuditorSummary> coAuditors,
    Completed completed,
    Cancelled cancelled,
    BillingSummary billing) {

  public AuditorAuditItem(
      Long id,
      String status,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalDateTime scheduledAt,
      LocalDateTime assignedAt,
      Store store,
      Vendor vendor,
      PmSummary projectManager,
      String proformaNumber,
      List<CoAuditorSummary> coAuditors,
      Completed completed,
      Cancelled cancelled) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        scheduledAt,
        assignedAt,
        store,
        vendor,
        projectManager,
        proformaNumber,
        coAuditors,
        completed,
        cancelled,
        null);
  }

  public record PmSummary(Long id, String name, String email) {}

  public record CoAuditorSummary(
      Long id, String name, String phoneNum, String type, boolean isCurrent) {}
}
