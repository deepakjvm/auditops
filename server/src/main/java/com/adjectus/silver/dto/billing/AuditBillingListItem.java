package com.adjectus.silver.dto.billing;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import java.time.LocalDate;
import java.util.List;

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
