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
    Double fixedPriceMetro,
    Double fixedPriceNonMetro,
    Double perPieceMetro,
    Double perPieceNonMetro,
    Integer stockThreshold,
    Double perAuditorPrice,
    Double perAuditorPriceMetro,
    Double perAuditorPriceNonMetro,
    LocalDateTime commercialCreatedAt,
    long completedAuditCount,
    long pendingAuditCount
) {}
