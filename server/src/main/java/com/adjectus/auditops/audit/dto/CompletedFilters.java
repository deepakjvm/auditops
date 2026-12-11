package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import com.adjectus.auditops.common.dto.DateRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CompletedFilters(
    Long clientId,
    String q,
    Long cityId,
    DateRange scheduledDateRange,
    Long vendorId,
    Long employeeId,
    Long variableId,
    Long brandId,
    DateRange dateRange,
    String billingStatus,
    Long pmId,
    Boolean isOyo,
    Map<String, JsonNode> gridFilters) {

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId,
      DateRange dateRange,
      String billingStatus,
      Long pmId,
      Boolean isOyo) {
    this(
        clientId,
        q,
        cityId,
        scheduledDateRange,
        vendorId,
        employeeId,
        variableId,
        brandId,
        dateRange,
        billingStatus,
        pmId,
        isOyo,
        null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId,
      DateRange dateRange,
      String billingStatus,
      Long pmId) {
    this(
        clientId,
        q,
        cityId,
        scheduledDateRange,
        vendorId,
        employeeId,
        variableId,
        brandId,
        dateRange,
        billingStatus,
        pmId,
        null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId,
      DateRange dateRange,
      String billingStatus) {
    this(
        clientId,
        q,
        cityId,
        scheduledDateRange,
        vendorId,
        employeeId,
        variableId,
        brandId,
        dateRange,
        billingStatus,
        null);
  }

  public CompletedFilters(Long clientId, String q, Long cityId, DateRange scheduledDateRange) {
    this(clientId, q, cityId, scheduledDateRange, null, null, null, null, null, null, null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, variableId, brandId, null, null);
  }

  public CompletedFilters(
      Long clientId,
      String q,
      Long cityId,
      DateRange scheduledDateRange,
      Long vendorId,
      Long employeeId,
      Long variableId,
      Long brandId,
      DateRange dateRange) {
    this(clientId, q, cityId, scheduledDateRange, vendorId, employeeId, variableId, brandId, dateRange, null);
  }

  public DateRange effectiveDateRange() {
    return scheduledDateRange != null ? scheduledDateRange : dateRange;
  }
}
