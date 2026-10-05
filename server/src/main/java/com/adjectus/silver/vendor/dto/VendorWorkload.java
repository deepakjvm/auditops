package com.adjectus.silver.vendor.dto;

public record VendorWorkload(
    Long id, String name, Long assigned, Long variables, Long today, Long completed, Long total) {}
