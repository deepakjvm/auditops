package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.AssignedVarRepository;

@Component
public class AssignedVarSeeder {
  private final AssignedVarRepository assignedVarRepo;

  public AssignedVarSeeder(AssignedVarRepository assignedVarRepository) {
    this.assignedVarRepo = assignedVarRepository;
  }

  public List<AssignedVariable> seed(List<Audit> audits, List<Variable> variables) {
    List<AssignedVariable> assignedVars = new ArrayList<>();

    for (int i = 0; i < 375; i++) {
      int vendorIdx = i % 25;
      int variableStart = vendorIdx * 30 + (i / 25) * 2;

      for (int j = 0; j < 2; j++) {
        AssignedVariable assignedVar = new AssignedVariable();
        assignedVar.setAudit(audits.get(i));

        assignedVar.setVariable(variables.get(variableStart + j));

        assignedVars.add(assignedVar);
      }
    }

    return assignedVarRepo.saveAll(assignedVars);
  }
}
