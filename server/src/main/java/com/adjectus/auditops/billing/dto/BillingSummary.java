package com.adjectus.auditops.billing.dto;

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
    LocalDateTime approvedAt,
    LocalDateTime disputedAt,
    LocalDateTime lastInteractionAt,
    int itemsCount,
    int disputedItemsCount,
    String rejectionReason) {

  public BillingSummary(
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
    this(
        id,
        status,
        disputeStatus,
        totalAmount,
        travelAmount,
        accommodationAmount,
        otherAmount,
        notes,
        submittedAt,
        null,
        null,
        null,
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
        null,
        null,
        null,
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
        null,
        null,
        null,
        itemsCount,
        0,
        null);
  }
}
