package com.adjectus.silver.exception;

public class PendingAuditBadRequest extends RuntimeException {
  public PendingAuditBadRequest(String message) {
    super(message);
  }
}
