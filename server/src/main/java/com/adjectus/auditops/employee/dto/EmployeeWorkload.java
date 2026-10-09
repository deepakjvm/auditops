package com.adjectus.auditops.employee.dto;

public record EmployeeWorkload(
    Long id, String name, Long today, Long assigned, Long completed, Long total) {}
