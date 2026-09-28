package com.adjectus.silver.dto.billing;

import java.time.LocalDate;
import java.util.List;

public record SubmitBillingRequest(
    String notes,
    List<SubmitBillingItem> items) {

  public record SubmitBillingItem(
      Long id,
      String category,
      String expenseType,
      Integer amount,
      Integer originalAmount,
      String pmStatus,
      Integer pmAmount,
      String pmNotes,
      String auditorNotes,
      Boolean isDiscarded,
      Boolean reAmounted,
      LocalDate billDate,
      String billNumber,
      String description,
      String fileUrl,
      String fileName) {}
}
