package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.InternalEmployee;

public interface InternalEmpRepository extends JpaRepository<InternalEmployee, Long> {
}
