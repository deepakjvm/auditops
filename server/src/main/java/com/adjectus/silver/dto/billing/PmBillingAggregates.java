package com.adjectus.silver.dto.billing;

public record PmBillingAggregates(
    long clientsCount,
    long auditsCount,
    long pendingApprovalCount,
    long disputedCount,
    long disputedSentCount,
    long disputedRespondedCount,
    long notSubmittedCount,
    long totalClaimAmount) {}
