package com.adjectus.auditops.city.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CityRequest(String name, String state, String zone, Boolean isMetro) {}
