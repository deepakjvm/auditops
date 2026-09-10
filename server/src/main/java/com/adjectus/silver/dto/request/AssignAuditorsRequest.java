package com.adjectus.silver.dto.request;

import java.util.List;

public record AssignAuditorsRequest(
    List<Long> auditIds, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {}
