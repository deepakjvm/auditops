package com.adjectus.silver.dto.response;

import java.time.LocalDate;

public interface PiShow {
  Long getId();

  String getNumber();

  Integer getAmount();

  LocalDate getCreationDate();

  String getInvoiceDocumentUrl();

  String getPurchaseOrderDocumentUrl();
}
