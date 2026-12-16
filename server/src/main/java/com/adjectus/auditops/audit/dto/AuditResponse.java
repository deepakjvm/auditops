package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record AuditResponse(
    Long id,
    LocalDate createdAt,
    Store store,
    ProformaInvoice proforma,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    Integer stockQty,
    Integer stockValue,
    String commercial,
    String note,
    LocalDate scheduledDate,
    LocalTime timeFrom,
    LocalTime timeTo,
    LocalDateTime assignedAt,
    String externalAccessToken,
    String projectManagerName,
    Integer mandays,
    String status,
    boolean isRescheduled,
    Integer rescheduledCount,
    List<AssignedEmployee> assignedEmps,
    @JsonAlias({"assignedVars", "assignedAgents"})
    List<AssignedAgent> assignedAgents,
    List<AssignedFreelancer> assignedFreelancers,
    List<Vendor> vendors,
    List<String> internalEmployees,
    Integer physicalStockQty,
    Double physicalStockValue,
    Double clientBillingAmount,
    Hotel hotel,
    LocalDate endDate,
    Boolean isMetro
) {
  @JsonProperty("assignedVars")
  public List<AssignedAgent> assignedVars() {
    return assignedAgents;
  }

  public AuditResponse(
      Long id,
      LocalDate createdAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      Integer stockQty,
      Integer stockValue,
      String commercial,
      String note,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      String externalAccessToken,
      String projectManagerName,
      Integer mandays,
      String status,
      boolean isRescheduled,
      Integer rescheduledCount,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      List<String> internalEmployees,
      Integer physicalStockQty,
      Double physicalStockValue,
        Double clientBillingAmount,
        Hotel hotel,
        LocalDate endDate) {
      this(
          id,
          createdAt,
          store,
          proforma,
          vendor,
          completed,
          cancelled,
          stockQty,
          stockValue,
          commercial,
          note,
          scheduledDate,
          timeFrom,
          timeTo,
          assignedAt,
          externalAccessToken,
          projectManagerName,
          mandays,
          status,
          isRescheduled,
          rescheduledCount,
          assignedEmps,
          assignedAgents,
          assignedFreelancers,
          vendors,
          internalEmployees,
          physicalStockQty,
          physicalStockValue,
          clientBillingAmount,
          hotel,
          endDate,
          null);
    }

  public AuditResponse(
      Long id,
      LocalDate createdAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      Integer stockQty,
      Integer stockValue,
      String commercial,
      String note,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      String externalAccessToken,
      String projectManagerName,
      Integer mandays,
      String status,
      boolean isRescheduled,
      Integer rescheduledCount,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      List<String> internalEmployees,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount,
      Hotel hotel
  ) {
    this(
        id,
        createdAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        stockQty,
        stockValue,
        commercial,
        note,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        externalAccessToken,
        projectManagerName,
        mandays,
        status,
        isRescheduled,
        rescheduledCount,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        internalEmployees,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        hotel,
        null
    );
  }

  public AuditResponse(
      Long id,
      LocalDate createdAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      Integer stockQty,
      Integer stockValue,
      String commercial,
      String note,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      String externalAccessToken,
      String projectManagerName,
      Integer mandays,
      String status,
      boolean isRescheduled,
      Integer rescheduledCount,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      List<String> internalEmployees,
      Integer physicalStockQty,
      Double physicalStockValue,
      Double clientBillingAmount
  ) {
    this(
        id,
        createdAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        stockQty,
        stockValue,
        commercial,
        note,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        externalAccessToken,
        projectManagerName,
        mandays,
        status,
        isRescheduled,
        rescheduledCount,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        internalEmployees,
        physicalStockQty,
        physicalStockValue,
        clientBillingAmount,
        null
    );
  }

  public AuditResponse(
      Long id,
      LocalDate createdAt,
      Store store,
      ProformaInvoice proforma,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      Integer stockQty,
      Integer stockValue,
      String commercial,
      String note,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      String externalAccessToken,
      String projectManagerName,
      Integer mandays,
      String status,
      boolean isRescheduled,
      Integer rescheduledCount,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors,
      List<String> internalEmployees
  ) {
    this(
        id,
        createdAt,
        store,
        proforma,
        vendor,
        completed,
        cancelled,
        stockQty,
        stockValue,
        commercial,
        note,
        scheduledDate,
        timeFrom,
        timeTo,
        assignedAt,
        externalAccessToken,
        projectManagerName,
        mandays,
        status,
        isRescheduled,
        rescheduledCount,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        internalEmployees,
        null,
        null,
        null
    );
  }

  public static AuditResponse from(
      Audit audit,
      List<AssignedEmployee> emps,
      List<AssignedAgent> agents,
      List<AssignedFreelancer> freelancers,
      List<Vendor> vendors) {
    if (audit == null) {
      return null;
    }

    List<AssignedEmployee> safeEmps = emps != null ? emps : Collections.emptyList();
    List<AssignedAgent> safeAgents = agents != null ? agents : Collections.emptyList();
    List<AssignedFreelancer> safeFreelancers = freelancers != null ? freelancers : Collections.emptyList();

    List<Vendor> safeVendors = vendors;
    if (safeVendors == null) {
      safeVendors = safeAgents.stream()
          .map(AssignedAgent::getVariable)
          .filter(Objects::nonNull)
          .map(v -> v.getVendor())
          .filter(Objects::nonNull)
          .distinct()
          .toList();
    }

    Vendor primaryVendor = safeVendors.isEmpty() ? null : safeVendors.get(0);

    List<String> internalEmployees = new ArrayList<>();
    for (AssignedEmployee ae : safeEmps) {
      if (ae.getEmployee() != null && ae.getEmployee().getName() != null) {
        internalEmployees.add(ae.getEmployee().getName());
      } else if (ae.getInternalAuditor() != null && ae.getInternalAuditor().getName() != null) {
        internalEmployees.add(ae.getInternalAuditor().getName());
      }
    }

    int mandays = safeEmps.size() + safeAgents.size() + safeFreelancers.size();

    Commercial effectiveCommercial = audit.getEffectiveCommercial();
    String commercial =
        effectiveCommercial != null ? effectiveCommercial.getCommercialType() : null;

    return new AuditResponse(
        audit.getId(),
        audit.getCreatedAt(),
        audit.getStore(),
        audit.getProforma(),
        primaryVendor,
        audit.getCompleted(),
        audit.getCancelled(),
        audit.getStockQty(),
        audit.getStockValue(),
        commercial,
        audit.getNote(),
        audit.getScheduledDate(),
        audit.getTimeFrom(),
        audit.getTimeTo(),
        audit.getAssignedAt(),
        audit.getExternalAccessToken(),
        audit.getProjectManagerName(),
        mandays,
        audit.getStatus(),
        audit.isRescheduled(),
        audit.getRescheduledCount(),
        safeEmps,
        safeAgents,
        safeFreelancers,
        safeVendors,
        internalEmployees,
        audit.getPhysicalStockQty(),
        audit.getPhysicalStockValue(),
        null,
        audit.getHotel(),
        audit.getEndDate(),
        Boolean.TRUE.equals(audit.getIsMetro())
    );
  }

  public static AuditResponse from(
      Audit audit,
      List<AssignedEmployee> emps,
      List<AssignedAgent> agents,
      List<AssignedFreelancer> freelancers) {
    return from(audit, emps, agents, freelancers, null);
  }
}
