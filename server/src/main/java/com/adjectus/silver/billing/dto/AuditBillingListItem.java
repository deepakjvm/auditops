package com.adjectus.silver.billing.dto;

import java.time.LocalDate;
import java.util.List;
import com.adjectus.silver.audit.AssignedEmployee;
import com.adjectus.silver.audit.AssignedVariable;
import com.adjectus.silver.audit.Cancelled;
import com.adjectus.silver.audit.Completed;
import com.adjectus.silver.city.City;
import com.adjectus.silver.store.Store;
import com.adjectus.silver.vendor.Vendor;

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
