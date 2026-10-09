package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;
import com.adjectus.auditops.store.Store;

public record PiAuditResponse(
    Long id, Store store, Integer stockQty, LocalDate scheduledDate, String status) {}
