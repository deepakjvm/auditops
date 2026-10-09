package com.adjectus.auditops.proforma.dto;

import java.time.LocalDate;
import java.util.List;

public record ProformaShow(
    Long id,
    String proformaNum,
    Integer proformaAmt,
    List<String> brands,
    List<String> auditTypes,
    Integer proformaGst,
    LocalDate creationDate,
    String clientName,
    Long clientId,
    Long auditsCnt) {
  public ProformaShow(
      Long id,
      String proformaNum,
      Integer proformaAmt,
      List<String> brands,
      List<String> auditTypes,
      Integer proformaGst,
      LocalDate creationDate) {
    this(
        id,
        proformaNum,
        proformaAmt,
        brands,
        auditTypes,
        proformaGst,
        creationDate,
        null,
        null,
        null);
  }
}
