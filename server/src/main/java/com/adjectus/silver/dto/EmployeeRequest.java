package com.adjectus.silver.dto;

public record EmployeeRequest(String firstName,
    String lastName,
    String maidenName,
    Integer age,
    String gender,
    String email) {
}
