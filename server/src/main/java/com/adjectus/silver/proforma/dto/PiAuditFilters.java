package com.adjectus.silver.proforma.dto;

import com.adjectus.silver.common.dto.DateRange;

public record PiAuditFilters(
    String q, Long cityId, DateRange scheduledDateRange, DateRange scheduledRange, String status) {

  public DateRange effectiveScheduledRange() {
    return scheduledDateRange != null ? scheduledDateRange : scheduledRange;
  }
}
