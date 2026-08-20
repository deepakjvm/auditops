package com.adjectus.silver.exception;

public class AuditBadRequestException extends RuntimeException {
  public AuditBadRequestException(String message) {
    super(message);
  }
}
