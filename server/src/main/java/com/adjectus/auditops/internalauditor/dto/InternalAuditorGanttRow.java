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
    List<GanttAssignmentItem> assignments,
    Boolean isProjectManager
) {
  public InternalAuditorGanttRow(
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
  ) {
    this(id, name, employeeCode, phoneNum, email, location, vehicle, isOyo, active, assignments, false);
  }
}
