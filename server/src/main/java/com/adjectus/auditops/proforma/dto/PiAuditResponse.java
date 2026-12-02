package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.store.Store;

public record PiAuditResponse(
    Long id, Store store, Integer stockQty, LocalDate scheduledDate, String status, Hotel hotel) {
  public PiAuditResponse(
      Long id, Store store, Integer stockQty, LocalDate scheduledDate, String status) {
    this(id, store, stockQty, scheduledDate, status, null);
  }
}
