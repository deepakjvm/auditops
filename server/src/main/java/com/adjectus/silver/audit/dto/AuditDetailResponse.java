package com.adjectus.silver.audit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.adjectus.silver.audit.AssignedEmployee;
import com.adjectus.silver.audit.AssignedVariable;
import com.adjectus.silver.audit.Cancelled;
import com.adjectus.silver.audit.Completed;
import com.adjectus.silver.proforma.ProformaInvoice;
import com.adjectus.silver.store.Store;
import com.adjectus.silver.vendor.Vendor;

public record AuditDetailResponse(
    Long id,
    String status,
    Integer stockQty,
    Integer stockValue,
    LocalDate scheduledDate,
    LocalDateTime scheduledAt,
    LocalDateTime assignedAt,
    Store store,
    ProformaInvoice proforma,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    List<AssignedEmployee> assignedEmps,
    List<AssignedVariable> assignedVars) {}
