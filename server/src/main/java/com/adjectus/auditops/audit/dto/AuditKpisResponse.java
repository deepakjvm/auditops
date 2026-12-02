package com.adjectus.auditops.audit.dto;

public record AuditKpisResponse(
    long pendingCount,
    long unscheduledCount,
    long unassignedCount,
    long todayCount,
    long tomorrowCount,
    long completedCount) {}
