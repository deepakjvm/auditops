package com.adjectus.silver.proforma.dto;

import java.time.LocalDate;
import com.adjectus.silver.store.Store;

public record PiAuditResponse(
    Long id, Store store, Integer stockQty, LocalDate scheduledDate, String status) {}
