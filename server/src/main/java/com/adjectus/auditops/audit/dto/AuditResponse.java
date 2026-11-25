package com.adjectus.auditops.audit.dto;

import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVendor;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
    LocalDateTime scheduledAt,
    LocalDateTime assignedAt,
    String externalAccessToken,
    String projectManagerName,
    Integer mandays,
    String status,
    boolean isRescheduled,
    Integer rescheduledCount,
    List<AssignedEmployee> assignedEmps,
    List<AssignedVariable> assignedVars,
    List<AssignedFreelancer> assignedFreelancers,
    List<AssignedVendor> assignedVendors,
    List<String> internalEmployees,
    Integer physicalStockQty,
    Double physicalStockValue,
    Double clientBillingAmount
) {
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
      LocalDateTime scheduledAt,
      LocalDateTime assignedAt,
      String externalAccessToken,
      String projectManagerName,
      Integer mandays,
      String status,
      boolean isRescheduled,
      Integer rescheduledCount,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars,
      List<AssignedFreelancer> assignedFreelancers,
      List<AssignedVendor> assignedVendors,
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
        scheduledAt,
        assignedAt,
        externalAccessToken,
        projectManagerName,
        mandays,
        status,
        isRescheduled,
        rescheduledCount,
        assignedEmps,
        assignedVars,
        assignedFreelancers,
        assignedVendors,
        internalEmployees,
        null,
        null,
        null
    );
  }

  public static AuditResponse from(
      Audit audit,
      List<AssignedEmployee> emps,
      List<AssignedVariable> vars,
      List<AssignedFreelancer> freelancers,
      List<AssignedVendor> vendors) {
    if (audit == null) {
      return null;
    }

    List<AssignedEmployee> safeEmps = emps != null ? emps : Collections.emptyList();
    List<AssignedVariable> safeVars = vars != null ? vars : Collections.emptyList();
    List<AssignedFreelancer> safeFreelancers = freelancers != null ? freelancers : Collections.emptyList();
    List<AssignedVendor> safeVendors = vendors != null ? vendors : Collections.emptyList();

    List<String> internalEmployees = new ArrayList<>();
    for (AssignedEmployee ae : safeEmps) {
      if (ae.getEmployee() != null && ae.getEmployee().getName() != null) {
        internalEmployees.add(ae.getEmployee().getName());
      } else if (ae.getInternalAuditor() != null && ae.getInternalAuditor().getName() != null) {
        internalEmployees.add(ae.getInternalAuditor().getName());
      }
    }

    int mandays = safeEmps.size() + safeVars.size() + safeFreelancers.size();

    return new AuditResponse(
        audit.getId(),
        audit.getCreatedAt(),
        audit.getStore(),
        audit.getProforma(),
        audit.getVendor(),
        audit.getCompleted(),
        audit.getCancelled(),
        audit.getStockQty(),
        audit.getStockValue(),
        audit.getCommercial(),
        audit.getNote(),
        audit.getScheduledDate(),
        audit.getTimeFrom(),
        audit.getTimeTo(),
        audit.getScheduledAt(),
        audit.getAssignedAt(),
        audit.getExternalAccessToken(),
        audit.getProjectManagerName(),
        mandays,
        audit.getStatus(),
        audit.isRescheduled(),
        audit.getRescheduledCount(),
        safeEmps,
        safeVars,
        safeFreelancers,
        safeVendors,
        internalEmployees,
        audit.getPhysicalStockQty(),
        audit.getPhysicalStockValue(),
        null
    );
  }
}
