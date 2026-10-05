package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;
import com.adjectus.silver.audit.AssignedEmpRepository;
import com.adjectus.silver.audit.AssignedEmployee;
import com.adjectus.silver.audit.Audit;
import com.adjectus.silver.employee.Employee;

@Component
public class AssignedEmpSeeder {
  private final AssignedEmpRepository assignedEmpRepo;

  public AssignedEmpSeeder(AssignedEmpRepository assignedEmpRepository) {
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public List<AssignedEmployee> seed(List<Audit> audits, List<Employee> employees) {
    List<AssignedEmployee> assignedEmps = new ArrayList<>();
    // 2000 completed + 500 assigned
    for (int i = 0; i < 2500; i++) {
      AssignedEmployee assignedEmp = new AssignedEmployee();
      assignedEmp.setAudit(audits.get(i));
      assignedEmp.setEmployee(employees.get(ThreadLocalRandom.current().nextInt(employees.size())));
      assignedEmps.add(assignedEmp);
    }

    if (!employees.isEmpty() && audits.size() >= 2500) {
      Employee primaryEmp = employees.get(0);
      assignedEmps.add(new AssignedEmployee(null, audits.get(0), primaryEmp));
      assignedEmps.add(new AssignedEmployee(null, audits.get(2000), primaryEmp));
      assignedEmps.add(new AssignedEmployee(null, audits.get(2001), primaryEmp));
      assignedEmps.add(new AssignedEmployee(null, audits.get(2002), primaryEmp));
    }

    return assignedEmpRepo.saveAll(assignedEmps);
  }
}
