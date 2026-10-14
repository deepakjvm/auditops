package com.adjectus.auditops.internalauditor.dto;

public record InternalAuditorWorkload(
    Long id, String name, Long today, Long assigned, Long completed, Long total) {}
