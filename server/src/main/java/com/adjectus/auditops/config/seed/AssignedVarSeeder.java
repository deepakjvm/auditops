package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.AssignedVarRepository;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVendor;
import com.adjectus.auditops.audit.AssignedVendorRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.vendor.Variable;

@Component
public class AssignedVarSeeder {
  private final AssignedVarRepository assignedVarRepo;
  private final AssignedVendorRepository assignedVendorRepo;

  public AssignedVarSeeder(
      AssignedVarRepository assignedVarRepository,
      AssignedVendorRepository assignedVendorRepository) {
    this.assignedVarRepo = assignedVarRepository;
    this.assignedVendorRepo = assignedVendorRepository;
  }

  public List<AssignedVariable> seed(List<Audit> audits, List<Variable> variables) {
    if (audits == null || audits.isEmpty() || variables == null || variables.isEmpty()) {
      return List.of();
    }
    List<AssignedVariable> assignedVars = new ArrayList<>();
    List<AssignedVendor> assignedVendors = new ArrayList<>();

    for (Audit audit : audits) {
      if (audit.getVendor() != null) {
        assignedVendors.add(new AssignedVendor(null, audit, audit.getVendor()));
        int variablesCnt = ThreadLocalRandom.current().nextInt(2, 4 + 1);
        List<Variable> vendorVars =
            variables.stream().filter(vari -> vari.getVendor().equals(audit.getVendor())).toList();
        for (int i = 0; i < Math.min(variablesCnt, vendorVars.size()); i++) {
          AssignedVariable assignedVariable = new AssignedVariable();
          assignedVariable.setAudit(audit);
          assignedVariable.setVariable(vendorVars.get(i));
          assignedVars.add(assignedVariable);
        }
      }
    }

    if (!assignedVendors.isEmpty()) {
      assignedVendorRepo.saveAll(assignedVendors);
    }

    if (!variables.isEmpty() && audits.size() >= 2500) {
      Variable primaryVar = variables.get(0);
      if (assignedVars.stream().noneMatch(av -> av.getAudit().equals(audits.get(1)) && av.getVariable().equals(primaryVar))) {
        assignedVars.add(new AssignedVariable(null, audits.get(1), primaryVar));
      }
      if (assignedVars.stream().noneMatch(av -> av.getAudit().equals(audits.get(2002)) && av.getVariable().equals(primaryVar))) {
        assignedVars.add(new AssignedVariable(null, audits.get(2002), primaryVar));
      }
      if (assignedVars.stream().noneMatch(av -> av.getAudit().equals(audits.get(2003)) && av.getVariable().equals(primaryVar))) {
        assignedVars.add(new AssignedVariable(null, audits.get(2003), primaryVar));
      }
    }

    return assignedVarRepo.saveAll(assignedVars);
  }
}
