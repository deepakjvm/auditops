package com.adjectus.auditops.auth.dto;

public record AuthResponse(
    String token,
    Long id,
    String name,
    String email,
    String role,
    String avatar,
    String auditorType,
    Long vendorId,
    String vendorName,
    String phoneNum,
    Boolean isOyo) {

  public AuthResponse(
      String token, Long id, String name, String email, String role, String avatar) {
    this(token, id, name, email, role, avatar, null, null, null, null, false);
  }

  public AuthResponse(
      String token,
      Long id,
      String name,
      String email,
      String role,
      String avatar,
      String auditorType,
      Long vendorId,
      String vendorName,
      String phoneNum) {
    this(token, id, name, email, role, avatar, auditorType, vendorId, vendorName, phoneNum, false);
  }
}
