package com.adjectus.auditops.internalauditor.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InternalAuditorRequest(
    String name,
    String employeeCode,
    String phoneNum,
    String email,
    String location,
    String vehicle,
    Boolean active,
    Boolean isOyo) {

  public InternalAuditorRequest(String name, String phoneNum) {
    this(name, null, phoneNum, null, null, null, null, null);
  }

  public InternalAuditorRequest(
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String location,
      String vehicle) {
    this(name, employeeCode, phoneNum, email, location, vehicle, null, null);
  }
}
