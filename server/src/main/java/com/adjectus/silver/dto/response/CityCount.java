package com.adjectus.silver.dto.response;

public record CityCount(
    Long id,
    String city,
    Long pending,
    Long scheduled,
    Long assigned,
    Long completed,
    Long total) {}
