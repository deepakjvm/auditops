package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.EmployeeRepository;

@Service
public class EmployeeService {
  private final EmployeeRepository repo;

  public EmployeeService(EmployeeRepository employeeRepository) {
    this.repo = employeeRepository;
  }

  public Page<Employee> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<Employee> getOne(long id) {
    return repo.findById(id);
  }

  public List<Employee> getMany(List<Long> ids) {
    return repo.findAllById(ids);
  }

  public Employee create(Employee employee) {
    return repo.save(employee);
  }

  public Employee update(Employee employee) {
    return repo.save(employee);
  }

  public void delete(Employee employee) {
    repo.delete(employee);
  }
}
