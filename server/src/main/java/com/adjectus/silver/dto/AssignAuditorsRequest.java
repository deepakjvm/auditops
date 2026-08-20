package com.adjectus.silver.dto;

import java.util.List;

public record AssignAuditorsRequest(List<Long> employeeIds, Long vendorId, List<Long> variableIds) {

}
