package com.adjectus.silver.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BrandRequest(
    String name,
    Long clientId
) {}
