package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVendor;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

public record AuditWithAuditors(
    Long id,
    Integer stockQty,
    Integer stockVal,
    LocalDate scheduledDate,
    LocalTime timeFrom,
    LocalTime timeTo,
    Store store,
    City city,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    List<AssignedEmployee> assignedEmps,
    List<AssignedVariable> assignedVars,
    List<AssignedFreelancer> assignedFreelancers,
    List<AssignedVendor> assignedVendors) {

  public AuditWithAuditors(
      Long id,
      Integer stockQty,
      Integer stockVal,
      LocalDate scheduledDate,
      Store store,
      City city,
      Vendor vendor,
      Completed completed,
      Cancelled cancelled,
      List<AssignedEmployee> assignedEmps,
      List<AssignedVariable> assignedVars) {
    this(
        id,
        stockQty,
        stockVal,
        scheduledDate,
        null,
        null,
        store,
        city,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedVars,
        List.of(),
        List.of());
  }
}
