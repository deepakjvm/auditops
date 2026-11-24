package com.adjectus.auditops.brand.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BrandRequest(
    String name,
    Long clientId,
    String commercialAgreementUrl,
    String commercialNo,
    String commercialType,
    Double fixedPrice,
    Double perPieceMetro,
    Double perPieceNonMetro,
    Integer stockThreshold,
    Double perAuditorPrice,
    JsonNode commercialSlabs) {}
