package com.adjectus.silver.dto.filter;

public record PiAuditFilters(
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    DateRange scheduledRange,
    String status) {

  public DateRange effectiveScheduledRange() {
    return scheduledDateRange != null ? scheduledDateRange : scheduledRange;
  }
}
