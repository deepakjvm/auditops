package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public interface PiAuditLi {
  Long getId();

  PiAuditStore getStore();

  PiAuditHotel getHotel();

  Integer getStockQty();

  LocalDate getAuditDate();

  default LocalDate getScheduledDate() {
    return getAuditDate();
  }

  LocalTime getTimeFrom();

  LocalTime getTimeTo();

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

  interface PiAuditHotel {
    String getOyoName();

    String getName();

    String getCode();

    PiAuditAddress getAddress();

    interface PiAuditAddress {
      PiAuditStore.PiAuditCity getCity();
    }
  }
}
