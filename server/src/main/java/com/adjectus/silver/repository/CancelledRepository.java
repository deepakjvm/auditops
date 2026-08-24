package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Cancelled;

public interface CancelledRepository extends JpaRepository<Cancelled, Long> {
}
