package com.adjectus.auditops.brand.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CommercialSlab(
    Integer minQty,
    Integer maxQty,
    String slabType,
    Double fixedPrice,
    Double perPieceMetro,
    Double perPieceNonMetro) {}
