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
    String phoneNum) {

  public AuthResponse(
      String token, Long id, String name, String email, String role, String avatar) {
    this(token, id, name, email, role, avatar, null, null, null, null);
  }
}
