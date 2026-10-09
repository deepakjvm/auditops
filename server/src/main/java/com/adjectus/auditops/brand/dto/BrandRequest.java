package com.adjectus.auditops.brand.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BrandRequest(String name, Long clientId) {}
