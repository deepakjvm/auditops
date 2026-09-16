package com.adjectus.silver.dto.response;

import com.adjectus.silver.entity.Audit;
import java.time.LocalDate;
import java.util.List;

public record ProformaCreateResponse(
    Long id,
    String number,
    Integer amount,
    Integer gst,
    LocalDate creationDate,
    List<Audit> audits,
    String invoiceDocumentUrl,
    String purchaseOrderDocumentUrl) {
  public ProformaCreateResponse(
      Long id,
      String number,
      Integer amount,
      Integer gst,
      LocalDate creationDate,
      List<Audit> audits) {
    this(id, number, amount, gst, creationDate, audits, null, null);
  }

  public ProformaCreateResponse(
      Long id,
      String number,
      Integer amount,
      Integer gst,
      LocalDate creationDate,
      List<Audit> audits,
      String invoiceDocumentUrl) {
    this(id, number, amount, gst, creationDate, audits, invoiceDocumentUrl, null);
  }
}
