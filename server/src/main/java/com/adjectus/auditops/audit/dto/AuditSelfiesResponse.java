package com.adjectus.auditops.audit.dto;

import java.time.LocalDate;
import java.util.List;

public record AuditSelfiesResponse(
    Long auditId,
    String storeName,
    String storeCode,
    String cityName,
    String brandName,
    String clientName,
    LocalDate scheduledDate,
    String shift,
    List<AuditSelfieDto> checkInSelfies,
    List<AuditSelfieDto> checkOutSelfies,
    boolean hasCheckIn,
    boolean hasCheckOut,
    boolean canComplete,
    int checkInCount,
    int checkOutCount,
    int maxAllowedPerType) {}
