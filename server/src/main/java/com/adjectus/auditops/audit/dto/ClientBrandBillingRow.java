package com.adjectus.auditops.audit.dto;

import java.time.LocalDateTime;

public record ClientBrandBillingRow(
    Long id,
    Long clientId,
    String clientName,
    Long brandId,
    String brandName,
    String commercialNo,
    String commercialType,
    String commercialSummary,
    String commercialAgreementUrl,
    Double fixedPrice,
    Double perPieceMetro,
    Double perPieceNonMetro,
    Integer stockThreshold,
    Double perAuditorPrice,
    LocalDateTime commercialCreatedAt,
    long completedAuditCount
) {}
