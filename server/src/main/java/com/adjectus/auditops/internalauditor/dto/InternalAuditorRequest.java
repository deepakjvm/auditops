package com.adjectus.auditops.internalauditor.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InternalAuditorRequest(
    String name,
    String employeeCode,
    String phoneNum,
    String email,
    String location,
    String vehicle) {

  public InternalAuditorRequest(String name, String phoneNum) {
    this(name, null, phoneNum, null, null, null);
  }
}
