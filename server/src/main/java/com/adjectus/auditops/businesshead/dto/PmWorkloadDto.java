package com.adjectus.auditops.businesshead.dto;

public record PmWorkloadDto(
    Long id,
    String name,
    String email,
    String avatar,
    String role,
    Boolean isOyo,
    long totalAudits,
    long completedAudits,
    long activeAudits,
    long scheduledAudits,
    long pendingAudits,
    long cancelledAudits,
    double completionRate,
    long proformaCount,
    long totalAmount,
    long totalGst
) {
  public PmWorkloadDto(
      Long id,
      String name,
      String email,
      String avatar,
      String role,
      long totalAudits,
      long completedAudits,
      long activeAudits,
      long scheduledAudits,
      long pendingAudits,
      long cancelledAudits,
      double completionRate,
      long proformaCount,
      long totalAmount,
      long totalGst
  ) {
    this(
        id,
        name,
        email,
        avatar,
        role,
        false,
        totalAudits,
        completedAudits,
        activeAudits,
        scheduledAudits,
        pendingAudits,
        cancelledAudits,
        completionRate,
        proformaCount,
        totalAmount,
        totalGst
    );
  }
}
