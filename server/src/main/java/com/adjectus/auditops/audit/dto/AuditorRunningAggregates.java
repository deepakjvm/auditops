package com.adjectus.auditops.audit.dto;

public record AuditorRunningAggregates(
    long clientsCount,
    long auditsCount,
    long todayCount,
    long storesCount,
    long criticalOverdueCount) {

  public AuditorRunningAggregates(
      long clientsCount, long auditsCount, long todayCount, long storesCount) {
    this(clientsCount, auditsCount, todayCount, storesCount, 0L);
  }
}
