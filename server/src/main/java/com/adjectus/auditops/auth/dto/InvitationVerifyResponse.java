package com.adjectus.auditops.auth.dto;

public record InvitationVerifyResponse(
    String email,
    String name,
    String role,
    String type,
    boolean valid,
    String message
) {
  public static InvitationVerifyResponse valid(String email, String name, String role, String type) {
    return new InvitationVerifyResponse(
        email, name, role, type != null ? type : "SETUP", true, "Token is valid");
  }

  public static InvitationVerifyResponse invalid(String message) {
    return new InvitationVerifyResponse(null, null, null, null, false, message);
  }
}
