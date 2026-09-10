package com.adjectus.silver.dto.response;

public record EmployeeWorkload(
    Long id, String name, Long today, Long assigned, Long completed, Long total) {}
