package com.adjectus.silver.dto;

public record PendingAuditsClient(
    Long id,
    String clientName,
    String clientRbm,
    String clientRbmNum,
    Long auditsCnt) {
}
