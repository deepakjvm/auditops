package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.common.dto.DateRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PendingFilters(
    Long clientId,
    String q,
    Long cityId,
    Long brandId,
    DateRange createdDateRange,
    DateRange dateRange,
    Long pmId,
    Boolean isOyo) {
  public PendingFilters(
      Long clientId,
      String q,
      Long cityId,
      Long brandId,
      DateRange createdDateRange,
      DateRange dateRange,
      Long pmId) {
    this(clientId, q, cityId, brandId, createdDateRange, dateRange, pmId, null);
  }

  public PendingFilters(
      Long clientId,
      String q,
      Long cityId,
      Long brandId,
      DateRange createdDateRange,
      DateRange dateRange) {
    this(clientId, q, cityId, brandId, createdDateRange, dateRange, null, null);
  }

  public PendingFilters(Long clientId, String q, Long cityId) {
    this(clientId, q, cityId, null, null, null, null, null);
  }

  public PendingFilters(Long clientId, String q, Long cityId, Long brandId) {
    this(clientId, q, cityId, brandId, null, null, null, null);
  }

  public PendingFilters(
      Long clientId, String q, Long cityId, Long brandId, DateRange createdDateRange) {
    this(clientId, q, cityId, brandId, createdDateRange, null, null, null);
  }

  public DateRange effectiveDateRange() {
    return createdDateRange != null ? createdDateRange : dateRange;
  }
}
