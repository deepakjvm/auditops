package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.oyo.hotel.Hotel;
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
    LocalDateTime assignedAt,
    Store store,
    ProformaInvoice proforma,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    List<AssignedEmployee> assignedEmps,
    @JsonAlias({"assignedVars", "assignedAgents"})
    List<AssignedAgent> assignedAgents,
    List<AssignedFreelancer> assignedFreelancers,
    List<Vendor> vendors,
    String externalAccessToken,
    Boolean canRejectFieldActivity,
    String note,
    Integer mandays,
    Integer physicalStockQty,
    Double physicalStockValue,
    Double clientBillingAmount,
    String clientBillingExplanation,
    Hotel hotel,
    Commercial auditCommercial,
    LocalDate endDate,
    Boolean isMetro) {

  public AuditDetailResponse(
      Long id,
      String status,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note,
      Integer mandays,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount,
      String clientBillingExplanation,
      Hotel hotel,
      Commercial auditCommercial,
      LocalDate endDate) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        mandays,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        clientBillingExplanation,
        hotel,
        auditCommercial,
        endDate,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note,
      Integer mandays,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount,
      String clientBillingExplanation,
      Hotel hotel,
      Commercial auditCommercial) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        mandays,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        clientBillingExplanation,
        hotel,
        auditCommercial,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note,
      Integer mandays,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount,
      String clientBillingExplanation,
      Hotel hotel) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        mandays,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        clientBillingExplanation,
        hotel,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note,
      Integer mandays,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount,
      String clientBillingExplanation) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        mandays,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        clientBillingExplanation,
        null);
  }

  @JsonProperty("assignedVars")
  public List<AssignedAgent> assignedVars() {
    return assignedAgents;
  }

  public AuditDetailResponse {
    if (vendor == null && vendors != null && !vendors.isEmpty()) {
      vendor = vendors.get(0);
    } else if (vendor == null && assignedAgents != null) {
      vendor = assignedAgents.stream()
          .map(AssignedAgent::getVariable)
          .filter(Objects::nonNull)
          .map(v -> v.getVendor())
          .filter(Objects::nonNull)
          .findFirst()
          .orElse(null);
    }
    if (vendors == null && assignedAgents != null) {
      vendors = assignedAgents.stream()
          .map(AssignedAgent::getVariable)
          .filter(Objects::nonNull)
          .map(v -> v.getVendor())
          .filter(Objects::nonNull)
          .distinct()
          .toList();
    }
    if (mandays == null) {
      mandays = (assignedEmps != null ? assignedEmps.size() : 0)
          + (assignedAgents != null ? assignedAgents.size() : 0)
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken,
      Boolean canRejectFieldActivity,
      String note,
      Integer mandays) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        canRejectFieldActivity,
        note,
        mandays,
        null,
        null,
        null,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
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
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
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
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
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
      LocalDateTime assignedAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      String externalAccessToken) {
    this(
        id,
        status,
        stockQty,
        stockValue,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        externalAccessToken,
        false);
  }
}
