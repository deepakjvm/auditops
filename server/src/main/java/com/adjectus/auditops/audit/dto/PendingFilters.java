package com.adjectus.auditops.audit.dto;

import com.adjectus.auditops.common.dto.DateRange;

public record PendingFilters(
    Long clientId,
    String q,
    Long cityId,
    Long brandId,
    DateRange createdDateRange,
    DateRange dateRange) {
  public PendingFilters(Long clientId, String q, Long cityId) {
    this(clientId, q, cityId, null, null, null);
  }

  public PendingFilters(Long clientId, String q, Long cityId, Long brandId) {
    this(clientId, q, cityId, brandId, null, null);
  }

  public PendingFilters(
      Long clientId, String q, Long cityId, Long brandId, DateRange createdDateRange) {
    this(clientId, q, cityId, brandId, createdDateRange, null);
  }

  public DateRange effectiveDateRange() {
    return createdDateRange != null ? createdDateRange : dateRange;
  }
}
