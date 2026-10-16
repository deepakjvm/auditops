package com.adjectus.auditops.proforma.dto;

public record AuditModification(
    int rowIndex,
    int rowNumber,
    String field,
    String columnHeader,
    String originalValue,
    String modifiedValue,
    String reason
) {}
