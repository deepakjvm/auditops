package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Employee;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
  List<Employee> findByIdIn(List<Long> ids);
}
