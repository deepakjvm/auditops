package com.adjectus.auditops.vendor.dto;

public record AvailableVendorDto(
    Long id,
    String name,
    String phoneNum,
    int availableVariablesCount,
    int totalVariablesCount,
    String displayName) {
  public AvailableVendorDto(
      Long id,
      String name,
      String phoneNum,
      int availableVariablesCount,
      int totalVariablesCount) {
    this(
        id,
        name,
        phoneNum,
        availableVariablesCount,
        totalVariablesCount,
        name + " (" + availableVariablesCount + ")");
  }
}
