package com.adjectus.silver.proforma.dto;

import com.adjectus.silver.common.dto.DateRange;
import com.adjectus.silver.common.dto.NumberRange;

public record ProformaFilters(
    Long clientId,
    String q,
    NumberRange piAmtRange,
    Long brandId,
    Long storeTypeId,
    Long cityId,
    DateRange creationRange) {}
