package com.adjectus.auditops.audit.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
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
    @JsonAlias("auditDate")
    @NotNull(message = "Scheduled date must not be null.") LocalDate scheduledDate,
    String reason,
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
        store,
        client,
        city,
        vendor);
  }
}
