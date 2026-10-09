package com.adjectus.auditops.proforma.dto;

import java.util.List;
import java.util.Map;

public record AuditsValidationResponse(
    boolean valid,
    int totalRows,
    int errorCount,
    List<String> fileErrors,
    List<AuditCellError> errors,
    List<Map<String, Object>> rows,
    List<String> columns
) {}
