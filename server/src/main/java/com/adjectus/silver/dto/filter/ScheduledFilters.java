package com.adjectus.silver.dto.filter;

public record ScheduledFilters(
    Long clientId, String q, Long cityId, DateRange scheduledDateRange, Long brandId) {
  public ScheduledFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null);
  }
}
