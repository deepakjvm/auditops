package com.adjectus.auditops.proforma.dto;

import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.dto.NumberRange;

public record ProformaFilters(
    Long clientId,
    String q,
    NumberRange piAmtRange,
    Long brandId,
    Long storeTypeId,
    Long cityId,
    DateRange creationRange) {}
