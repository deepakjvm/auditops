package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;

public interface PiAuditLi {
  Long getId();

  PiAuditStore getStore();

  Integer getStockQty();

  LocalDate getScheduledDate();

  interface PiAuditStore {
    String getName();

    String getCode();

    PiAuditBrand getBrand();

    PiAuditCity getCity();

    interface PiAuditCity {
      String getName();

      String getZone();
    }

    interface PiAuditBrand {
      PiAuditClient getClient();

      interface PiAuditClient {
        String getName();
      }
    }
  }
}
