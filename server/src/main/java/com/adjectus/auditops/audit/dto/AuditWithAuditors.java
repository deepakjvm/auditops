package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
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
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.oyo.hotel.Hotel;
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
    @JsonAlias({"assignedVars", "assignedAgents"})
    List<AssignedAgent> assignedAgents,
    List<AssignedFreelancer> assignedFreelancers,
    List<Vendor> vendors,
    Hotel hotel) {

  public AuditWithAuditors(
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
      List<AssignedAgent> assignedAgents,
      List<AssignedFreelancer> assignedFreelancers,
      List<Vendor> vendors) {
    this(
        id,
        stockQty,
        stockVal,
        scheduledDate,
        timeFrom,
        timeTo,
        store,
        city,
        vendor,
        completed,
        cancelled,
        assignedEmps,
        assignedAgents,
        assignedFreelancers,
        vendors,
        null);
  }

  @JsonProperty("assignedVars")
  public List<AssignedAgent> assignedVars() {
    return assignedAgents;
  }

  public AuditWithAuditors {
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
  }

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
      List<AssignedAgent> assignedAgents) {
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
        assignedAgents,
        List.of(),
        List.of());
  }
}
