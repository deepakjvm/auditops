package com.adjectus.silver.dto.billing;

import java.time.LocalDate;
import java.util.List;

public record SubmitBillingRequest(
    String notes,
    List<SubmitBillingItem> items) {

  public record SubmitBillingItem(
      String category,
      String expenseType,
      Integer amount,
      LocalDate billDate,
      String billNumber,
      String description,
      String fileUrl,
      String fileName) {}
}
