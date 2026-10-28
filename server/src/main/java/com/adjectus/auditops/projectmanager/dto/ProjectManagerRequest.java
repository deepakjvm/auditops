package com.adjectus.auditops.projectmanager.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectManagerRequest(
    String name,
    String employeeCode,
    String phoneNum,
    String email,
    Boolean active,
    Boolean isOyo) {

  public ProjectManagerRequest(String name, String email) {
    this(name, null, null, email, null, false);
  }

  public ProjectManagerRequest(String name, String employeeCode, String phoneNum, String email) {
    this(name, employeeCode, phoneNum, email, null, false);
  }

  public ProjectManagerRequest(
      String name, String employeeCode, String phoneNum, String email, Boolean active) {
    this(name, employeeCode, phoneNum, email, active, false);
  }
}
