package com.adjectus.silver.dto.auditor;

public record AuditorDueAggregates(
    long clientsCount,
    long auditsCount,
    long todayCount,
    long overdueCount,
    long storesCount,
    long criticalOverdueCount) {

  public AuditorDueAggregates(
      long clientsCount, long auditsCount, long todayCount, long overdueCount, long storesCount) {
    this(clientsCount, auditsCount, todayCount, overdueCount, storesCount, 0L);
  }
}
