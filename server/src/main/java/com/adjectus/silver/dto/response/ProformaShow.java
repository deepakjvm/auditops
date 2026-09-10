package com.adjectus.silver.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ProformaShow(
    Long id,
    String proformaNum,
    Integer proformaAmt,
    List<String> brands,
    List<String> auditTypes,
    Integer proformaGst,
    LocalDate creationDate) {}
