package com.adjectus.auditops.proforma.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.dto.NumberRange;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProformaFilters(
    Long clientId,
    String q,
    NumberRange piAmtRange,
    Long brandId,
    String storeType,
    Long cityId,
    DateRange creationRange,
    String quickFilter,
    Map<String, JsonNode> gridFilters) {

  public ProformaFilters(
      Long clientId,
      String q,
      NumberRange piAmtRange,
      Long brandId,
      String storeType,
      Long cityId,
      DateRange creationRange) {
    this(clientId, q, piAmtRange, brandId, storeType, cityId, creationRange, null, null);
  }
}
