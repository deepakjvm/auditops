package com.adjectus.auditops.billing.dto;

public record PmBillingAggregates(
    long clientsCount,
    long auditsCount,
    long pendingApprovalCount,
    long disputedCount,
    long disputedSentCount,
    long disputedRespondedCount,
    long notSubmittedCount,
    long approvedCount,
    long totalClaimAmount,
    long totalApprovedAmount) {

  public PmBillingAggregates(
      long clientsCount,
      long auditsCount,
      long pendingApprovalCount,
      long disputedCount,
      long disputedSentCount,
      long disputedRespondedCount,
      long notSubmittedCount,
      long totalClaimAmount) {
    this(
        clientsCount,
        auditsCount,
        pendingApprovalCount,
        disputedCount,
        disputedSentCount,
        disputedRespondedCount,
        notSubmittedCount,
        0L,
        totalClaimAmount,
        0L);
  }
}
