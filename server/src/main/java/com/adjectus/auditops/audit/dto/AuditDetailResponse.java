package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVendor;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

public record AuditDetailResponse(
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
    ProformaInvoice proforma,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    List<AssignedEmployee> assignedEmps,
    List<AssignedVariable> assignedVars,
    List<AssignedFreelancer> assignedFreelancers,
    List<AssignedVendor> assignedVendors,
    String externalAccessToken,
    Boolean canRejectFieldActivity,
    String note,
    Integer mandays) {

  public AuditDetailResponse {
    if (mandays == null) {
      mandays = (assignedEmps != null ? assignedEmps.size() : 0)
          + (assignedVars != null ? assignedVars.size() : 0)
          + (assignedFreelancers != null ? assignedFreelancers.size() : 0);
    }
  }

  public AuditDetailResponse(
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
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars,
      List<AssignedFreelancer> assignedFreelancers,
      List<AssignedVendor> assignedVendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        scheduledAt,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        assignedFreelancers,
        assignedVendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        null);
  }

  public AuditDetailResponse(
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
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars,
      List<AssignedFreelancer> assignedFreelancers,
      List<AssignedVendor> assignedVendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        scheduledAt,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        assignedFreelancers,
        assignedVendors,
        externalAccessToken,
        canRejectFieldActivity,
        null);
  }

  public AuditDetailResponse(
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
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars,
      List<AssignedFreelancer> assignedFreelancers,
      List<AssignedVendor> assignedVendors,
      String externalAccessToken) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        scheduledAt,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        assignedFreelancers,
        assignedVendors,
        externalAccessToken,
        false,
        null);
  }

  public AuditDetailResponse(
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
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars,
      List<AssignedFreelancer> assignedFreelancers,
      List<AssignedVendor> assignedVendors) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        scheduledAt,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        assignedFreelancers,
        assignedVendors,
        null,
        false,
        null);
  }

  public AuditDetailResponse(
      Long id,
      String status,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalDateTime scheduledAt,
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars) {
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
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        List.of(),
        List.of(),
        null,
        false,
        null);
  }
}
