package com.adjectus.auditops.audit.dto;

public record DashboardStatsResponse(
    long pendingCount,
    long unscheduledCount,
    long unassignedCount,
    long todayCount,
    long tomorrowCount,
    long completedCount,
    long rescheduledCount,
    long unassignedWithin2Days,
    long unscheduledFor7Days
) {}
