package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Employee;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
  List<Employee> findAllByIdIn(List<Long> ids);
}
