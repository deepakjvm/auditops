package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.util.List;

public record Upcoming(
    Long id,
    LocalDate scheduledDate,
    String storeCode,
    String store,
    String city,
    String client,
    List<String> internalEmployees,
    List<Long> employeeIds,
    String vendor,
    String status,
    Long vendorId,
    List<Long> vendorIds,
    List<String> vendors,
    String agent,
    Long agentId,
    List<Long> agentIds,
    String freelancer,
    List<String> freelancers,
    List<Long> freelancerIds) {

  public Upcoming(
      Long id,
      LocalDate scheduledDate,
      String store,
      String city,
      String client,
      List<String> internalEmployees,
      List<Long> employeeIds,
      String vendor,
      String status,
      Long vendorId,
      List<Long> vendorIds,
      List<String> vendors,
      String agent,
      Long agentId,
      List<Long> agentIds,
      String freelancer,
      List<String> freelancers,
      List<Long> freelancerIds) {
    this(
        id,
        scheduledDate,
        null,
        store,
        city,
        client,
        internalEmployees,
        employeeIds,
        vendor,
        status,
        vendorId,
        vendorIds,
        vendors,
        agent,
        agentId,
        agentIds,
        freelancer,
        freelancers,
        freelancerIds);
  }

  public Upcoming(
      Long id,
      LocalDate scheduledDate,
      String store,
      String city,
      String client,
      List<String> internalEmployees,
      String vendor,
      String status,
      Long vendorId,
      List<Long> vendorIds,
      List<String> vendors,
      String agent,
      Long agentId,
      List<Long> agentIds,
      String freelancer,
      List<String> freelancers,
      List<Long> freelancerIds) {
    this(
        id,
        scheduledDate,
        store,
        city,
        client,
        internalEmployees,
        List.of(),
        vendor,
        status,
        vendorId,
        vendorIds,
        vendors,
        agent,
        agentId,
        agentIds,
        freelancer,
        freelancers,
        freelancerIds);
  }

  public Upcoming(
      Long id,
      LocalDate scheduledDate,
      String store,
      String city,
      String client,
      List<String> internalEmployees,
      String vendor,
      String status,
      Long vendorId,
      String agent,
      Long agentId,
      List<Long> agentIds,
      String freelancer,
      List<String> freelancers,
      List<Long> freelancerIds) {
    this(
        id,
        scheduledDate,
        store,
        city,
        client,
        internalEmployees,
        vendor,
        status,
        vendorId,
        vendorId != null ? List.of(vendorId) : List.of(),
        vendor != null ? List.of(vendor) : List.of(),
        agent,
        agentId,
        agentIds,
        freelancer,
        freelancers,
        freelancerIds);
  }

  public Upcoming(
      Long id,
      LocalDate scheduledDate,
      String store,
      String city,
      String client,
      List<String> internalEmployees,
      String vendor,
      String status) {
    this(
        id,
        scheduledDate,
        store,
        city,
        client,
        internalEmployees,
        vendor,
        status,
        null,
        List.of(),
        List.of(),
        null,
        null,
        List.of(),
        null,
        List.of(),
        List.of());
  }

  public Upcoming(
      Long id,
      LocalDate scheduledDate,
      String store,
      String city,
      String client,
      List<String> internalEmployees,
      String vendor) {
    this(id, scheduledDate, store, city, client, internalEmployees, vendor, null);
  }
}
