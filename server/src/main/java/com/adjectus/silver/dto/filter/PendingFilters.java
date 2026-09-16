package com.adjectus.silver.dto.filter;

public record PendingFilters(Long clientId, String q, Long cityId, Long brandId) {
  public PendingFilters(Long clientId, String q, Long cityId) {
    this(clientId, q, cityId, null);
  }
}
