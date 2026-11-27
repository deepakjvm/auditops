package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public record AuditSelfieDto(
    Long id,
    String type,
    String selfieUrl,
    String uploaderName,
    String uploaderEmail,
    String uploaderType,
    Long uploaderId,
    LocalDateTime createdAt,
    @JsonProperty("isOwner") boolean isOwner,
    Boolean storagePurged,
    LocalDateTime purgedAt) {}
