package com.adjectus.auditops.billing.dto;

import java.time.LocalDate;
import java.util.List;

public record BillingItemDto(
    Long id,
    String category,
    String expenseType,
    Integer amount,
    Integer originalAmount,
    Integer advanceAmount,
    Boolean billProvided,
    Boolean sharedWithOthers,
    List<Long> sharedAuditorIds,
    List<SharedAuditorSummary> sharedAuditors,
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
    String fileName) {

  public record SharedAuditorSummary(Long id, String name, String email) {}
}
