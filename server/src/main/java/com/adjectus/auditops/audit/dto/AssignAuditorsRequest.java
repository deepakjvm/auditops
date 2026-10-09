package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AssignAuditorsRequest(
    List<Long> auditIds,
    List<Long> employeeIds,
    Long vendorId,
    List<Long> vendorIds,
    List<Long> variableIds,
    List<Long> freelancerIds,
    String timeFrom,
    String timeTo) {

  public AssignAuditorsRequest(
      List<Long> auditIds, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    this(
        auditIds,
        employeeIds,
        vendorId,
        vendorId != null ? List.of(vendorId) : List.of(),
        variableIds,
        List.of(),
        null,
        null);
  }

  public AssignAuditorsRequest(
      List<Long> auditIds,
      List<Long> employeeIds,
      Long vendorId,
      List<Long> vendorIds,
      List<Long> variableIds,
      List<Long> freelancerIds) {
    this(auditIds, employeeIds, vendorId, vendorIds, variableIds, freelancerIds, null, null);
  }

  public List<Long> getEffectiveVendorIds() {
    List<Long> ids = new ArrayList<>();
    if (vendorIds != null) {
      ids.addAll(vendorIds);
    }
    if (vendorId != null && !ids.contains(vendorId)) {
      ids.add(vendorId);
    }
    return ids;
  }

  public LocalTime getParsedTimeFrom() {
    return parseTime(timeFrom);
  }

  public LocalTime getParsedTimeTo() {
    return parseTime(timeTo);
  }

  private static LocalTime parseTime(String val) {
    if (val == null || val.isBlank()) return null;
    val = val.trim();
    if (val.length() == 5) {
      return LocalTime.parse(val, DateTimeFormatter.ofPattern("HH:mm"));
    }
    return LocalTime.parse(val);
  }
}
