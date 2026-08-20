package com.adjectus.silver.dto;

public record ScheduledClientLi(
    Long id,
    String clientName,
    String clientRbm,
    String clientRbmNum,
    Long auditsCnt) {
}
