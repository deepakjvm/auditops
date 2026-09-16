package com.adjectus.silver.dto.filter;

public record CompletedFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long vendorId,
    Long employeeId,
    Long variableId,
    Long brandId) {
  public CompletedFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null);
  }
}
