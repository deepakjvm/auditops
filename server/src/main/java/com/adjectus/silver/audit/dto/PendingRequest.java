package com.adjectus.silver.audit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.adjectus.silver.city.City;
import com.adjectus.silver.client.Client;
import com.adjectus.silver.store.Store;
import com.adjectus.silver.vendor.Vendor;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PendingRequest(
    Long id,
    LocalDate requestDate,
    Integer stockQty,
    Integer stockValue,
    @NotNull(message = "Scheduled date must not be null.") LocalDate scheduledDate,
    LocalDateTime scheduledAt,
    Store store,
    Client client,
    City city,
    Vendor vendor) {}
