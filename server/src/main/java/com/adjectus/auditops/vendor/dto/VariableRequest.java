package com.adjectus.auditops.vendor.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VariableRequest(
    String name,
    String phoneNum,
    Long vendorId,
    String location,
    String email) {}

