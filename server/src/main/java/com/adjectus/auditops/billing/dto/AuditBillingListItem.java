package com.adjectus.auditops.billing.dto;

import java.time.LocalDate;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

public record AuditBillingListItem(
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
    @JsonAlias({"assignedVars", "assignedAgents"})
    List<AssignedAgent> assignedAgents,
    BillingSummary billing,
    Hotel hotel) {

  public AuditBillingListItem(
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
      List<AssignedAgent> assignedAgents,
      BillingSummary billing) {
    this(
        id,
        stockQty,
        stockVal,
        scheduledDate,
        store,
        city,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        billing,
        null);
  }

  @JsonProperty("assignedVars")
  public List<AssignedAgent> assignedVars() {
    return assignedAgents;
  }
}
