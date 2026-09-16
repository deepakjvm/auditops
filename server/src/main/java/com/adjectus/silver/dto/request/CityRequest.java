package com.adjectus.silver.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CityRequest(
    String name,
    String state,
    String zone,
    Boolean isMetro
) {}
