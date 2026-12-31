package com.adjectus.auditops.billing.dto;

import java.util.List;

public record CreateDraftBillingRequest(
    List<Long> auditIds,
    String notes,
    List<SubmitBillingRequest.SubmitBillingItem> items) {}
