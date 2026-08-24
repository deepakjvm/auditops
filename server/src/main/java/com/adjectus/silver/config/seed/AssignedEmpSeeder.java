package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;

@Component
public class AssignedEmpSeeder {
  private final AssignedEmpRepository assignedEmpRepo;

  public AssignedEmpSeeder(AssignedEmpRepository assignedEmpRepository) {
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public List<AssignedEmployee> seed(List<Audit> audits, List<Employee> employees) {
    List<AssignedEmployee> assignedEmps = new ArrayList<>();

    for (int i = 0; i < 300; i++) {
      AssignedEmployee assignedEmp = new AssignedEmployee();

      assignedEmp.setAudit(audits.get(i));
      assignedEmp.setEmployee(employees.get(i));

      assignedEmps.add(assignedEmp);
    }

    return assignedEmpRepo.saveAll(assignedEmps);
  }
}
