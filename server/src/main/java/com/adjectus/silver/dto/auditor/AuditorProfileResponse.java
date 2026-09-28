package com.adjectus.silver.dto.auditor;

public record AuditorProfileResponse(
    Long id,
    String name,
    String email,
    String phoneNum,
    String role,
    String auditorType,
    Long vendorId,
    String vendorName,
    String avatar,
    AuditorStats stats) {

  public record AuditorStats(
      long assignedCount,
      long todayCount,
      long next7DaysCount,
      long completedCount,
      long totalStockCounted,
      long totalStockValueCounted,
      long dueCount,
      long billingCount) {

    public AuditorStats(
        long assignedCount,
        long todayCount,
        long next7DaysCount,
        long completedCount,
        long totalStockCounted,
        long totalStockValueCounted,
        long dueCount) {
      this(
          assignedCount,
          todayCount,
          next7DaysCount,
          completedCount,
          totalStockCounted,
          totalStockValueCounted,
          dueCount,
          0);
    }

    public AuditorStats(
        long assignedCount,
        long todayCount,
        long next7DaysCount,
        long completedCount,
        long totalStockCounted,
        long totalStockValueCounted) {
      this(
          assignedCount,
          todayCount,
          next7DaysCount,
          completedCount,
          totalStockCounted,
          totalStockValueCounted,
          todayCount,
          0);
    }
  }
}
