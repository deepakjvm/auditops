package com.adjectus.silver.dto;

public record AuditRequest(
    String partyName,
    String distributorId,
    String contactNum,
    String email,
    String type,
    String state,
    String city,
    String zone,
    String address,
    Boolean isPending,
    Long clientId) {
}
