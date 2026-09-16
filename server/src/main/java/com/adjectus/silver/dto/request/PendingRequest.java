package com.adjectus.silver.dto.request;

import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PendingRequest(
    Long id,
    LocalDate requestDate,
    Integer stockQty,
    Integer stockValue,
    LocalDate scheduledDate,
    LocalDateTime scheduledAt,
    Store store,
    Client client,
    City city,
    Vendor vendor) {}
