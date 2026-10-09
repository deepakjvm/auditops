package com.adjectus.auditops.audit.dto;

import com.adjectus.auditops.common.dto.DateRange;

public record CancelledFilters(
    Long clientId,
    String q,
    Long cityId,
    Long brandId,
    DateRange cancelledDateRange,
    DateRange dateRange) {

  public CancelledFilters(Long clientId, String q, Long cityId) {
    this(clientId, q, cityId, null, null, null);
  }

  public CancelledFilters(Long clientId, String q, Long cityId, Long brandId) {
    this(clientId, q, cityId, brandId, null, null);
  }

  public DateRange effectiveDateRange() {
    return cancelledDateRange != null ? cancelledDateRange : dateRange;
  }
}
