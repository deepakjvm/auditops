package com.adjectus.silver.dto.billing;

import java.time.LocalDate;

public record BillingItemDto(
    Long id,
    String category,
    String expenseType,
    Integer amount,
    LocalDate billDate,
    String billNumber,
    String description,
    String fileUrl,
    String fileName) {}
