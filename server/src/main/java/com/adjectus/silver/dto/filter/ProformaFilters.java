package com.adjectus.silver.dto.filter;

public record ProformaFilters(
    Long clientId,
    String q,
    NumberRange piAmtRange,
    Long brandId,
    Long storeTypeId,
    Long cityId,
    DateRange creationRange) {}
