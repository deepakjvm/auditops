package com.adjectus.auditops.audit.dto;

public record AuditorDueAggregates(
    long clientsCount,
    long auditsCount,
    long todayCount,
    long storesCount,
    long criticalOverdueCount) {

  public AuditorDueAggregates(
      long clientsCount, long auditsCount, long todayCount, long storesCount) {
    this(clientsCount, auditsCount, todayCount, storesCount, 0L);
  }
}
