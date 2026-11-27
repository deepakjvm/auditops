package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public record AuditQcMediaDto(
    Long id,
    String mediaType,
    String mediaUrl,
    String originalFilename,
    Long fileSizeBytes,
    Double durationSeconds,
    String uploaderName,
    String uploaderEmail,
    String uploaderType,
    Long uploaderId,
    LocalDateTime createdAt,
    @JsonProperty("isOwner") boolean isOwner,
    Boolean storagePurged,
    LocalDateTime purgedAt) {}
