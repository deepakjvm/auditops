package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.internalauditor.InternalAuditor;

@Component
public class AssignedEmpSeeder {
  private final AssignedEmpRepository assignedEmpRepo;

  public AssignedEmpSeeder(AssignedEmpRepository assignedEmpRepository) {
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public List<AssignedEmployee> seed(List<Audit> audits, List<InternalAuditor> employees) {
    if (employees == null || employees.isEmpty()) {
      return List.of();
    }

    List<AssignedEmployee> assignedEmps = new ArrayList<>();

    // 2000 completed audits (indices 0 to 1999)
    for (int i = 0; i < Math.min(2000, audits.size()); i++) {
      if (i == 0) {
        // Explicit primary employee assignment is handled below
        continue;
      }
      AssignedEmployee assignedEmp = new AssignedEmployee();
      assignedEmp.setAudit(audits.get(i));
      assignedEmp.setEmployee(employees.get(ThreadLocalRandom.current().nextInt(employees.size())));
      assignedEmps.add(assignedEmp);
    }

    // 500 assigned audits (indices 2000 to 2499)
    // Not all assigned audits have to have an internal employee assigned:
    // audits with an assigned vendor can have only vendor auditors, while
    // audits without a vendor must have an internal employee assigned.
    int assignedEnd = Math.min(2500, audits.size());
    for (int i = 2000; i < assignedEnd; i++) {
      Audit audit = audits.get(i);
      if (i == 2000 || i == 2001 || i == 2002) {
        // Explicit primary employee assignment is handled below
        continue;
      }
      if (i == 2003 && audit.getVendor() != null) {
        // Pure vendor audit - deliberately no employee assigned
        continue;
      }

      if (audit.getVendor() == null) {
        // No vendor: internal employee is required for the audit to be assigned
        AssignedEmployee assignedEmp = new AssignedEmployee();
        assignedEmp.setAudit(audit);
        assignedEmp.setEmployee(employees.get(ThreadLocalRandom.current().nextInt(employees.size())));
        assignedEmps.add(assignedEmp);
      } else {
        // Vendor assigned: internal employee is optional (~20% dual-assigned, rest vendor-only)
        if (ThreadLocalRandom.current().nextInt(1, 5 + 1) == 1) {
          AssignedEmployee assignedEmp = new AssignedEmployee();
          assignedEmp.setAudit(audit);
          assignedEmp.setEmployee(employees.get(ThreadLocalRandom.current().nextInt(employees.size())));
          assignedEmps.add(assignedEmp);
        }
      }
    }

    if (audits.size() >= 2500) {
      InternalAuditor primaryEmp = employees.get(0);
      if (assignedEmps.stream().noneMatch(ae -> ae.getAudit().equals(audits.get(0)) && ae.getEmployee().equals(primaryEmp))) {
        assignedEmps.add(new AssignedEmployee(null, audits.get(0), primaryEmp));
      }
      if (assignedEmps.stream().noneMatch(ae -> ae.getAudit().equals(audits.get(2000)) && ae.getEmployee().equals(primaryEmp))) {
        assignedEmps.add(new AssignedEmployee(null, audits.get(2000), primaryEmp));
      }
      if (assignedEmps.stream().noneMatch(ae -> ae.getAudit().equals(audits.get(2001)) && ae.getEmployee().equals(primaryEmp))) {
        assignedEmps.add(new AssignedEmployee(null, audits.get(2001), primaryEmp));
      }
      if (assignedEmps.stream().noneMatch(ae -> ae.getAudit().equals(audits.get(2002)) && ae.getEmployee().equals(primaryEmp))) {
        assignedEmps.add(new AssignedEmployee(null, audits.get(2002), primaryEmp));
      }
    }

    // Deduplicate any audit-employee pairs defensively
    List<AssignedEmployee> uniqueAssignedEmps = new ArrayList<>();
    java.util.Set<String> seenPairs = new java.util.HashSet<>();
    for (AssignedEmployee ae : assignedEmps) {
      Audit a = ae.getAudit();
      InternalAuditor e = ae.getEmployee();
      if (a != null && e != null) {
        String key = System.identityHashCode(a) + "_" + (e.getId() != null ? e.getId() : System.identityHashCode(e));
        if (seenPairs.add(key)) {
          uniqueAssignedEmps.add(ae);
        }
      }
    }

    return assignedEmpRepo.saveAll(uniqueAssignedEmps);
  }
}
