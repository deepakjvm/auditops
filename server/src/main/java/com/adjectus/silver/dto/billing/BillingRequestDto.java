package com.adjectus.silver.dto.billing;

import java.time.LocalDateTime;
import java.util.List;

public record BillingRequestDto(
    Long id,
    Long auditId,
    String status,
    String disputeStatus,
    Integer totalAmount,
    Integer travelAmount,
    Integer accommodationAmount,
    Integer otherAmount,
    String notes,
    String rejectionReason,
    LocalDateTime submittedAt,
    LocalDateTime approvedAt,
    LocalDateTime disputedAt,
    List<BillingItemDto> items,
    String auditorName,
    String projectManagerName,
    String storeName,
    String storeCode,
    String clientName,
    String brandName,
    String cityName) {}
