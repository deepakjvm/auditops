package com.adjectus.silver.dto.response;

import java.time.LocalDate;
import java.util.List;

public record Upcoming(
    Long id,
    LocalDate scheduledDate,
    String store,
    String city,
    String client,
    List<String> internalEmployees,
    String vendor) {}
