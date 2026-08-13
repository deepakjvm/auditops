package com.adjectus.silver.dto;

public record InternalEmpRequest(String firstName,
    String lastName,
    String maidenName,
    Integer age,
    String gender,
    String email) {
}
