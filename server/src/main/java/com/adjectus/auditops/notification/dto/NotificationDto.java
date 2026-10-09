package com.adjectus.auditops.notification.dto;

import java.time.LocalDateTime;

public record NotificationDto(
    Long id,
    String recipientEmail,
    String recipientRole,
    String title,
    String message,
    String type,
    String link,
    Boolean isRead,
    LocalDateTime createdAt,
    LocalDateTime readAt) {}
