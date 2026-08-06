package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Auditor;

public interface AuditorRepository extends JpaRepository<Auditor, Long> {
}
