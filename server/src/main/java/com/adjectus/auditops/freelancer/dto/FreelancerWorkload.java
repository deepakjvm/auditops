package com.adjectus.auditops.freelancer.dto;

public record FreelancerWorkload(
    Long id, String name, Long assigned, Long completed, Long total) {}
