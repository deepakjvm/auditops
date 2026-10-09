package com.adjectus.auditops.audit.dto;

public record AuditorCompletedAggregates(
    long clientsCount,
    long auditsCount,
    long totalStockCounted,
    long totalStockValueCounted,
    long disputedAuditsCount) {

  public AuditorCompletedAggregates(
      long clientsCount, long auditsCount, long totalStockCounted, long totalStockValueCounted) {
    this(clientsCount, auditsCount, totalStockCounted, totalStockValueCounted, 0L);
  }
}
