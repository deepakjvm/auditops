package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.AuditManager;

public interface AuditMgrRepository extends JpaRepository<AuditManager, Long> {
}
