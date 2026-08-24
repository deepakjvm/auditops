package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.AssignedEmployee;

public interface AssignedEmpRepository extends JpaRepository<AssignedEmployee, Long> {
  List<AssignedEmployee> findAllByAuditCompletedIsNull();
  // for seeder
  List<AssignedEmployee> findAllByAuditIdIn(List<Long> id);
}
