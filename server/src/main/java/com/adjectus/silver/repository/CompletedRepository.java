package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Completed;

public interface CompletedRepository extends JpaRepository<Completed, Long> {
}
