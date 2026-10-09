package com.adjectus.auditops.proforma.dto;

import org.springframework.web.multipart.MultipartFile;

public record ProformaCreateRequest(
    String number,
    Integer amount,
    MultipartFile auditsFile,
    MultipartFile invoiceDocument,
    MultipartFile purchaseOrderDocument,
    Long clientId,
    String client,
    String regionalBizMgr,
    String rbmNum) {
  public ProformaCreateRequest(String number, Integer amount, MultipartFile auditsFile) {
    this(number, amount, auditsFile, null, null, null, null, null, null);
  }

  public ProformaCreateRequest(
      String number, Integer amount, MultipartFile auditsFile, MultipartFile invoiceDocument) {
    this(number, amount, auditsFile, invoiceDocument, null, null, null, null, null);
  }

  public ProformaCreateRequest(
      String number,
      Integer amount,
      MultipartFile auditsFile,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument) {
    this(
        number, amount, auditsFile, invoiceDocument, purchaseOrderDocument, null, null, null, null);
  }
}
