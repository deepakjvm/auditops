package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PendingRequest(
    Long id,
    LocalDate requestDate,
    Integer stockQty,
    Integer stockValue,
    @NotNull(message = "Scheduled date must not be null.") LocalDate scheduledDate,
    String reason,
    LocalDateTime scheduledAt,
    Store store,
    Client client,
    City city,
    Vendor vendor) {

  public PendingRequest(
      Long id,
      LocalDate requestDate,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalDateTime scheduledAt,
      Store store,
      Client client,
      City city,
      Vendor vendor) {
    this(
        id,
        requestDate,
        stockQty,
        stockValue,
        scheduledDate,
        null,
        scheduledAt,
        store,
        client,
        city,
        vendor);
  }
}
