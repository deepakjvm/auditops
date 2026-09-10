package com.adjectus.silver.dto.response;

public record ClientListItem(
    Long id, String clientName, String clientRbm, String clientRbmNum, Long auditsCnt) {}
