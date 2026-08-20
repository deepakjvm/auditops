package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.AssignedEmployee;

public interface AssignedEmpRepository extends JpaRepository<AssignedEmployee, Long> {
}
