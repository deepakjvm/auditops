package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.AssignedInternalEmployee;

public interface AssignedIntEmpRepository extends JpaRepository<AssignedInternalEmployee, Long> {
}
