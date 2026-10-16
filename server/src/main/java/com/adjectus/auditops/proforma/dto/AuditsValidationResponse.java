package com.adjectus.auditops.proforma.dto;

import java.util.List;
import java.util.Map;

public record AuditsValidationResponse(
    boolean valid,
    int totalRows,
    int errorCount,
    List<String> fileErrors,
    List<AuditCellError> errors,
    List<AuditModification> modifications,
    List<Map<String, Object>> rows,
    List<String> columns
) {
  public AuditsValidationResponse(
      boolean valid,
      int totalRows,
      int errorCount,
      List<String> fileErrors,
      List<AuditCellError> errors,
      List<Map<String, Object>> rows,
      List<String> columns) {
    this(valid, totalRows, errorCount, fileErrors, errors, List.of(), rows, columns);
  }
}
