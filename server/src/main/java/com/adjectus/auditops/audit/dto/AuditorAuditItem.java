package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.billing.dto.BillingSummary;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

public record AuditorAuditItem(
    Long id,
    String status,
    Integer stockQty,
    Integer stockValue,
    LocalDate scheduledDate,
    LocalTime timeFrom,
    LocalTime timeTo,
    LocalDateTime scheduledAt,
    LocalDateTime assignedAt,
    Store store,
    Vendor vendor,
    PmSummary projectManager,
    String proformaNumber,
    List<CoAuditorSummary> coAuditors,
    Completed completed,
    Cancelled cancelled,
    BillingSummary billing,
    String reachedSelfieUrl,
    LocalDateTime reachedAt,
    String leavingSelfieUrl,
    LocalDateTime leavingAt) {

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
      Cancelled cancelled,
      BillingSummary billing) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        null,
        null,
        scheduledAt,
        assignedAt,
        store,
        vendor,
        projectManager,
        proformaNumber,
        coAuditors,
        completed,
        cancelled,
        billing,
        null,
        null,
        null,
        null);
  }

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
        null,
        null,
        scheduledAt,
        assignedAt,
        store,
        vendor,
        projectManager,
        proformaNumber,
        coAuditors,
        completed,
        cancelled,
        null,
        null,
        null,
        null,
        null);
  }

  public record PmSummary(Long id, String name, String email) {}

  public record CoAuditorSummary(
      Long id,
      String name,
      String phoneNum,
      String type,
      boolean isCurrent,
      String reachedSelfieUrl,
      LocalDateTime reachedAt,
      String leavingSelfieUrl,
      LocalDateTime leavingAt) {
    public CoAuditorSummary(
        Long id, String name, String phoneNum, String type, boolean isCurrent) {
      this(id, name, phoneNum, type, isCurrent, null, null, null, null);
    }
  }
}
