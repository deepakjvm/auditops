package com.adjectus.auditops.audit.dto;

public record AuditSummaryResponse(
    long clientsCount,
    long auditsCount,
    Long todayCount,
    Long dueCount,
    Long upcomingCount) {
  public AuditSummaryResponse(long clientsCount, long auditsCount) {
    this(clientsCount, auditsCount, null, null, null);
  }
}
