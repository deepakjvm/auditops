package com.adjectus.auditops.billing.dto;

import java.time.LocalDate;

public record BillingItemDto(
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
