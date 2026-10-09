package com.adjectus.auditops.billing.dto;

import java.time.LocalDate;
import java.util.List;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

public record AuditBillingListItem(
    Long id,
    Integer stockQty,
    Integer stockVal,
    LocalDate scheduledDate,
    Store store,
    City city,
    Vendor vendor,
    Completed completed,
    Cancelled cancelled,
    List<AssignedEmployee> assignedEmps,
    List<AssignedVariable> assignedVars,
    BillingSummary billing) {}
