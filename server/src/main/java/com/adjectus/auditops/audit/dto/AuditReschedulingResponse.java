package com.adjectus.auditops.audit.dto;

import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRescheduling;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.store.Store;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record AuditReschedulingResponse(
    Long id,
    Long auditId,
    String storeName,
    String storeCode,
    String address,
    String cityName,
    String clientName,
    String brandName,
    String projectManagerName,
    String currentStatus,
    LocalDate previousDate,
    LocalDate newDate,
    String reason,
    String rescheduledByName,
    String rescheduledByEmail,
    LocalDateTime rescheduledAt,
    Audit audit) {

  public static AuditReschedulingResponse from(AuditRescheduling r) {
    Audit a = r.getAudit();
    Store s = a != null ? a.getStore() : null;
    City c = s != null ? s.getCity() : null;
    Brand b = s != null ? s.getBrand() : null;
    Client cl = b != null ? b.getClient() : null;
    ProjectManager pm =
        a != null && a.getProforma() != null ? a.getProforma().getProjectManager() : null;

    return new AuditReschedulingResponse(
        r.getId(),
        a != null ? a.getId() : null,
        s != null ? s.getName() : null,
        s != null ? s.getCode() : null,
        s != null ? s.getAddress() : null,
        c != null ? c.getName() : null,
        cl != null ? cl.getName() : null,
        b != null ? b.getName() : null,
        pm != null ? pm.getName() : null,
        a != null ? a.getStatus() : null,
        r.getPreviousDate(),
        r.getNewDate(),
        r.getReason(),
        r.getRescheduledByName(),
        r.getRescheduledByEmail(),
        r.getRescheduledAt(),
        a);
  }
}
