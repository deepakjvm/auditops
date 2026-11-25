package com.adjectus.auditops.internalauditor.dto;

import java.util.List;

public record InternalAuditorGanttRow(
    Long id,
    String name,
    String employeeCode,
    String phoneNum,
    String email,
    String location,
    String vehicle,
    Boolean isOyo,
    Boolean active,
    List<GanttAssignmentItem> assignments
) {}
