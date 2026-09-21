package com.adjectus.silver.dto.request;

public record EmployeeRequest(
    String name,
    String phoneNum,
    String email,
    String designation,
    String vehicle) {
  public EmployeeRequest(String name, String phoneNum) {
    this(name, phoneNum, null, null, null);
  }
}
