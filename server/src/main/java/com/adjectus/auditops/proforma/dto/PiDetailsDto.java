package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;

public record PiDetailsDto(
    Long id,
    String number,
    Integer amount,
    LocalDate creationDate,
    String invoiceDocumentUrl,
    String purchaseOrderDocumentUrl
) implements PiShow {
  @Override
  public Long getId() {
    return id;
  }

  @Override
  public String getNumber() {
    return number;
  }

  @Override
  public Integer getAmount() {
    return amount;
  }

  @Override
  public LocalDate getCreationDate() {
    return creationDate;
  }

  @Override
  public String getInvoiceDocumentUrl() {
    return invoiceDocumentUrl;
  }

  @Override
  public String getPurchaseOrderDocumentUrl() {
    return purchaseOrderDocumentUrl;
  }
}
