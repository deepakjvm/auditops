package com.adjectus.silver.dto.auditor;

import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
    Cancelled cancelled) {

  public record PmSummary(Long id, String name, String email) {}

  public record CoAuditorSummary(
      Long id, String name, String phoneNum, String type, boolean isCurrent) {}
}
