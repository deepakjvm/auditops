package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.common.dto.DateRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AllocatedFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long vendorId,
    Long employeeId,
    Long freelancerId,
    Long variableId,
    Long brandId,
    DateRange dateRange,
    String status,
    Long pmId,
    Boolean isOyo) {
  public AllocatedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long freelancerId,
      Long variableId,
      Long brandId,
      DateRange dateRange,
      String status,
      Long pmId) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, freelancerId, variableId, brandId, dateRange, status, pmId, null);
  }

  public AllocatedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long freelancerId,
      Long variableId,
      Long brandId,
      DateRange dateRange,
      String status) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, freelancerId, variableId, brandId, dateRange, status, null, null);
  }

  public AllocatedFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null, null, null, null, null, null);
  }

  public AllocatedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, null, variableId, brandId, null, null, null, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
