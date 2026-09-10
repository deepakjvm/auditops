package com.adjectus.silver.service;

import com.adjectus.silver.dto.response.EmployeeWorkload;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class EmployeeService {
  private final EmployeeRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;

  public EmployeeService(
      EmployeeRepository employeeRepository, AssignedEmpRepository assignedEmpRepository) {
    this.repo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public Page<Employee> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<Employee> getOne(long id) {
    return repo.findById(id);
  }

  public List<Employee> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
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

  public List<EmployeeWorkload> getEmployeeWorkload() {
    Pageable pageable = PageRequest.of(0, 20);
    return assignedEmpRepo.getEmployeeWorkload(pageable);
  }
}
