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
    List<Audit> audits) {}
