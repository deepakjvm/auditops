package com.adjectus.silver.dto.response;

import com.adjectus.silver.entity.Store;
import java.time.LocalDate;

public record PiAuditResponse(
    Long id,
    Store store,
    Integer stockQty,
    LocalDate scheduledDate,
    String status) {}
