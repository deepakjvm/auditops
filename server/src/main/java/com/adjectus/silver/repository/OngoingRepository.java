package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Ongoing;

public interface OngoingRepository extends JpaRepository<Ongoing, Long> {
}
