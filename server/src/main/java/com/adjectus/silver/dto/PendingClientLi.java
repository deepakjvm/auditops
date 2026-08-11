package com.adjectus.silver.dto;

public record PendingClientLi(
    Long id,
    String clientName,
    String clientRbm,
    String clientRbmNum,
    Long auditsCnt) {
}
