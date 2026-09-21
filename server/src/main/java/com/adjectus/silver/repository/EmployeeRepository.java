package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Employee;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EmployeeRepository
    extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {
  List<Employee> findByIdIn(List<Long> ids);

  Optional<Employee> findByEmailIgnoreCase(String email);

  Page<Employee> findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCase(
      String name, String phoneNum, Pageable pageable);
}
