package com.adjectus.silver.dto.response;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
