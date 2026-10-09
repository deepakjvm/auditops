package com.adjectus.auditops.proforma.dto;

import java.util.List;

public record AuditCellError(
    int rowIndex,
    int rowNumber,
    String field,
    String columnHeader,
    String message,
    String rawValue,
    List<String> suggestions
) {
  public AuditCellError(
      int rowIndex,
      int rowNumber,
      String field,
      String columnHeader,
      String message,
      String rawValue) {
    this(rowIndex, rowNumber, field, columnHeader, message, rawValue, List.of());
  }
}
