package com.adjectus.auditops.audit.dto;

import com.adjectus.auditops.common.dto.DateRange;

public record CompletedFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long vendorId,
    Long employeeId,
    Long variableId,
    Long brandId,
    DateRange dateRange,
    String billingStatus) {

  public CompletedFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null, null, null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, variableId, brandId, null, null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId,
      DateRange dateRange) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, variableId, brandId, dateRange, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
