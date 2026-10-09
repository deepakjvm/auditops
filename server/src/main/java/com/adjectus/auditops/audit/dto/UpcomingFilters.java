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
    DateRange dateRange) {

  public UpcomingFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, null, null, null, scheduledDateRange, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
