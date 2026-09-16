package com.adjectus.silver.dto.filter;

public record AllocatedFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long vendorId,
    Long employeeId,
    Long variableId,
    Long brandId) {
  public AllocatedFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null);
  }
}
