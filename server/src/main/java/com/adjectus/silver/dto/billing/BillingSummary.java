package com.adjectus.silver.dto.billing;

import java.time.LocalDateTime;

public record BillingSummary(
    Long id,
    String status,
    Integer totalAmount,
    Integer travelAmount,
    Integer accommodationAmount,
    Integer otherAmount,
    String notes,
    LocalDateTime submittedAt,
    int itemsCount) {}
