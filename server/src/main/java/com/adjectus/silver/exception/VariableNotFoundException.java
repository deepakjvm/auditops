package com.adjectus.silver.exception;

public class VariableNotFoundException extends RuntimeException {
  public VariableNotFoundException(String message) {
    super(message);
  }
}
