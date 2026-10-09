package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.util.List;

public record Upcoming(
    Long id,
    LocalDate scheduledDate,
    String store,
    String city,
    String client,
    List<String> internalEmployees,
    String vendor,
    String status) {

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
