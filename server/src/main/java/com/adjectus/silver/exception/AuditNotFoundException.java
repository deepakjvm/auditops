package com.adjectus.silver.exception;

public class AuditNotFoundException extends RuntimeException {
  public AuditNotFoundException(String message) {
    super(message);
  }
}
