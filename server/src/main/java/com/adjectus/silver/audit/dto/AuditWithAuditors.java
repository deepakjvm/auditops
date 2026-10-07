package com.adjectus.silver.audit.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import com.adjectus.silver.audit.AssignedEmployee;
import com.adjectus.silver.audit.AssignedFreelancer;
import com.adjectus.silver.audit.AssignedVariable;
import com.adjectus.silver.audit.AssignedVendor;
import com.adjectus.silver.audit.Cancelled;
import com.adjectus.silver.audit.Completed;
import com.adjectus.silver.city.City;
import com.adjectus.silver.store.Store;
import com.adjectus.silver.vendor.Vendor;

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
