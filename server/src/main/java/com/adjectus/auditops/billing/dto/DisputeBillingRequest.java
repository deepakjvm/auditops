package com.adjectus.auditops.billing.dto;

import java.util.List;

public record DisputeBillingRequest(
    String remarks,
    List<DisputeBillingItem> items) {

  public record DisputeBillingItem(
      Long id,
      String pmStatus,
      Integer pmAmount,
      String pmNotes) {}
}
