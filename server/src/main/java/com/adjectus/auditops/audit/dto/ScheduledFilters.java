package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.common.dto.DateRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScheduledFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long brandId,
    DateRange dateRange,
    Boolean missed,
    Long pmId,
    Boolean isOyo) {
  public ScheduledFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long brandId,
      DateRange dateRange,
      Boolean missed,
      Long pmId) {
    this(clientId, q, cityId, scheduledDateRange, brandId, dateRange, missed, pmId, null);
  }

  public ScheduledFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long brandId,
      DateRange dateRange,
      Boolean missed) {
    this(clientId, q, cityId, scheduledDateRange, brandId, dateRange, missed, null, null);
  }

  public ScheduledFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null, null);
  }

  public ScheduledFilters(
      Long clientId, String q, Long cityId, DateRange scheduledDateRange, Long brandId) {
    this(clientId, q, cityId, scheduledDateRange, brandId, null, null, null, null);
  }

  public ScheduledFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long brandId,
      DateRange dateRange) {
    this(clientId, q, cityId, scheduledDateRange, brandId, dateRange, null, null, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
