package com.adjectus.silver.dto.auditor;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AuditorCompleteRequest(
    @NotNull(message = "Stock quantity is required") Integer stockQty,
    @NotNull(message = "Stock value is required") Integer stockValue,
    LocalDate date,
    String notes,
    String signOffCopyUrl) {
  public AuditorCompleteRequest(
      Integer stockQty, Integer stockValue, LocalDate date, String notes) {
    this(stockQty, stockValue, date, notes, null);
  }
}
