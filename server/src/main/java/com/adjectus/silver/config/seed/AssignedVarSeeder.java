package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.AssignedVarRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class AssignedVarSeeder {
  private final AssignedVarRepository assignedVarRepo;

  public AssignedVarSeeder(AssignedVarRepository assignedVarRepository) {
    this.assignedVarRepo = assignedVarRepository;
  }

  public List<AssignedVariable> seed(List<Audit> audits, List<Variable> variables) {
    List<AssignedVariable> assignedVars = new ArrayList<>();

    for (Audit audit : audits) {
      if (audit.getVendor() != null) {
        AssignedVariable assignedVariable = new AssignedVariable();
        int variablesCnt = ThreadLocalRandom.current().nextInt(2, 4 + 1);
        List<Variable> vendorVars =
            variables.stream().filter(vari -> vari.getVendor().equals(audit.getVendor())).toList();
        for (int i = 0; i < variablesCnt; i++) {
          assignedVariable.setAudit(audit);
          assignedVariable.setVariable(vendorVars.get(i));
        }
        assignedVars.add(assignedVariable);
      }
    }

    return assignedVarRepo.saveAll(assignedVars);
  }
}
