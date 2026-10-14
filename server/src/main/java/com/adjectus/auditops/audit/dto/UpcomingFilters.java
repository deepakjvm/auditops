package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.common.dto.DateRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpcomingFilters(
    Long clientId,
    String q,
    Long cityId,
    Long vendorId,
    Long employeeId,
    String status,
    DateRange scheduledDateRange,
    DateRange dateRange,
    Long pmId) {

  public UpcomingFilters(
      Long clientId,
      String q,
      Long cityId,
      Long vendorId,
      Long employeeId,
      String status,
      DateRange scheduledDateRange,
      DateRange dateRange) {
    this(clientId, q, cityId, vendorId, employeeId, status, scheduledDateRange, dateRange, null);
  }

  public UpcomingFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, null, null, null, scheduledDateRange, null, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
