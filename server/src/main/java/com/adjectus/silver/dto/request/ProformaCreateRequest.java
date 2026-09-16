package com.adjectus.silver.dto.request;

import org.springframework.web.multipart.MultipartFile;

public record ProformaCreateRequest(
    String number,
    Integer amount,
    MultipartFile auditsFile,
    MultipartFile invoiceDocument,
    MultipartFile purchaseOrderDocument) {
  public ProformaCreateRequest(String number, Integer amount, MultipartFile auditsFile) {
    this(number, amount, auditsFile, null, null);
  }

  public ProformaCreateRequest(
      String number, Integer amount, MultipartFile auditsFile, MultipartFile invoiceDocument) {
    this(number, amount, auditsFile, invoiceDocument, null);
  }
}
