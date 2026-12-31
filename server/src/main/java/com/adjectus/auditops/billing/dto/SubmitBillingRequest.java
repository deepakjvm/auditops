package com.adjectus.auditops.billing.dto;

import java.time.LocalDate;
import java.util.List;

public record SubmitBillingRequest(
    String notes,
    List<SubmitBillingItem> items,
    Boolean noClaim) {

  public SubmitBillingRequest(String notes, List<SubmitBillingItem> items) {
    this(notes, items, false);
  }

  public record SubmitBillingItem(
      Long id,
      String category,
      String expenseType,
      Integer amount,
      Integer originalAmount,
      Integer advanceAmount,
      Boolean billProvided,
      Boolean sharedWithOthers,
      List<Long> sharedAuditorIds,
      String travelFrom,
      String travelTo,
      String vehicle,
      String foodType,
      String accommodationName,
      String accommodationAddress,
      String productService,
      String pmStatus,
      Integer pmAmount,
      String pmNotes,
      String auditorNotes,
      LocalDate billDate,
      String billNumber,
      String description,
      String fileUrl,
      String fileName) {}
}
