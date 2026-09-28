package com.adjectus.silver.dto.billing;

import java.time.LocalDateTime;

public record BillingSummary(
    Long id,
    String status,
    String disputeStatus,
    Integer totalAmount,
    Integer travelAmount,
    Integer accommodationAmount,
    Integer otherAmount,
    String notes,
    LocalDateTime submittedAt,
    int itemsCount,
    int disputedItemsCount,
    String rejectionReason) {

  public BillingSummary(
      Long id,
      String status,
      Integer totalAmount,
      Integer travelAmount,
      Integer accommodationAmount,
      Integer otherAmount,
      String notes,
      LocalDateTime submittedAt,
      int itemsCount,
      int disputedItemsCount,
      String rejectionReason) {
    this(
        id,
        status,
        null,
        totalAmount,
        travelAmount,
        accommodationAmount,
        otherAmount,
        notes,
        submittedAt,
        itemsCount,
        disputedItemsCount,
        rejectionReason);
  }

  public BillingSummary(
      Long id,
      String status,
      Integer totalAmount,
      Integer travelAmount,
      Integer accommodationAmount,
      Integer otherAmount,
      String notes,
      LocalDateTime submittedAt,
      int itemsCount) {
    this(
        id,
        status,
        null,
        totalAmount,
        travelAmount,
        accommodationAmount,
        otherAmount,
        notes,
        submittedAt,
        itemsCount,
        0,
        null);
  }
}
