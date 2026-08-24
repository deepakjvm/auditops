package com.adjectus.silver.dto;

import java.time.LocalDate;
import java.util.List;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;

public record AuditWithAuditors(Long id, LocalDate requestDate, Integer stockQty, Integer stockVal,
    LocalDate scheduledDate, Store store, City city, Vendor vendor, Completed completed, Cancelled cancelled,
    List<AssignedEmployee> assignedEmps, List<AssignedVariable> assignedVars) {

}
