package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.InternalEmployee;
import com.adjectus.silver.entity.AssignedInternalEmployee;
import com.adjectus.silver.repository.AssignedIntEmpRepository;

@Service
public class AssignedIntEmpService {
  private final AssignedIntEmpRepository repo;

  public AssignedIntEmpService(AssignedIntEmpRepository assignedInternalEmployeeRepository) {
    this.repo = assignedInternalEmployeeRepository;
  }

  public List<InternalEmployee> getEmployees() {
    List<AssignedInternalEmployee> assignedIntEmps = repo.findAll();
    return assignedIntEmps.stream().map((assignedInt) -> assignedInt.getInternalEmp()).toList();
  }

  public List<AssignedInternalEmployee> createMultiple(List<AssignedInternalEmployee> assignedIntEmps) {
    return repo.saveAll(assignedIntEmps);
  }
}
