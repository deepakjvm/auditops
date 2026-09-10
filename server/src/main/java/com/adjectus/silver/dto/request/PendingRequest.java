package com.adjectus.silver.dto.request;

import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import java.time.LocalDate;

public record PendingRequest(
    Long id,
    LocalDate requestDate,
    Integer stockQty,
    Integer stockValue,
    LocalDate scheduledDate,
    Store store,
    Client client,
    City city,
    Vendor vendor) {}
