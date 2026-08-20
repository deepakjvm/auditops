package com.adjectus.silver.dto;

public record AllocatedClientLi(
    Long id,
    String clientName,
    String clientRbm,
    String clientRbmNum,
    Long auditsCnt) {
}
