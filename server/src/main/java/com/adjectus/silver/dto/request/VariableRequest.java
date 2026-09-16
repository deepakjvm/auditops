package com.adjectus.silver.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VariableRequest(String name, String phoneNum, Long vendorId) {}
