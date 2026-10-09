package com.adjectus.auditops.proforma.dto;

public record ProformaSummaryResponse(
    long clientsCount, long proformasCount, long auditsCount, long totalAmount) {
  public ProformaSummaryResponse(long clientsCount, long auditsCount, long totalAmount) {
    this(clientsCount, 0, auditsCount, totalAmount);
  }
}
