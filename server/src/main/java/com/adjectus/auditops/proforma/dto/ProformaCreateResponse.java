package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;
import java.util.List;
import com.adjectus.auditops.audit.Audit;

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
