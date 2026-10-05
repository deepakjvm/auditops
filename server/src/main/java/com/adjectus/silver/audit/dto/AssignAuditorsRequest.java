package com.adjectus.silver.audit.dto;

import java.util.List;

public record AssignAuditorsRequest(
    List<Long> auditIds, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {}
