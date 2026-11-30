package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.Vendor;

@Component
public class AssignedAgentSeeder {
  private final AssignedAgentRepository assignedAgentRepo;

  public AssignedAgentSeeder(AssignedAgentRepository assignedAgentRepository) {
    this.assignedAgentRepo = assignedAgentRepository;
  }

  public List<AssignedAgent> seed(List<Audit> audits, List<Variable> variables) {
    if (audits == null || audits.isEmpty() || variables == null || variables.isEmpty()) {
      return List.of();
    }
    List<AssignedAgent> assignedAgents = new ArrayList<>();

    Map<Vendor, List<Variable>> varsByVendor =
        variables.stream()
            .filter(v -> v.getVendor() != null)
            .collect(Collectors.groupingBy(Variable::getVendor));
    List<Vendor> vendors = new ArrayList<>(varsByVendor.keySet());

    if (!vendors.isEmpty()) {
      for (int aIdx = 0; aIdx < audits.size(); aIdx++) {
        // assign variables to about half the audits
        if (aIdx % 2 == 0) {
          Audit audit = audits.get(aIdx);
          Vendor vendor = vendors.get(ThreadLocalRandom.current().nextInt(vendors.size()));
          List<Variable> vendorVars = varsByVendor.getOrDefault(vendor, List.of());
          int variablesCnt = ThreadLocalRandom.current().nextInt(2, 4 + 1);
          for (int i = 0; i < Math.min(variablesCnt, vendorVars.size()); i++) {
            AssignedAgent assignedAgent = new AssignedAgent();
            assignedAgent.setAudit(audit);
            assignedAgent.setVariable(vendorVars.get(i));
            assignedAgents.add(assignedAgent);
          }
        }
      }
    }

    if (!variables.isEmpty() && audits.size() >= 2500) {
      Variable primaryVar = variables.get(0);
      if (assignedAgents.stream().noneMatch(aa -> aa.getAudit().equals(audits.get(1)) && aa.getVariable().equals(primaryVar))) {
        assignedAgents.add(new AssignedAgent(null, audits.get(1), primaryVar));
      }
      if (assignedAgents.stream().noneMatch(aa -> aa.getAudit().equals(audits.get(2002)) && aa.getVariable().equals(primaryVar))) {
        assignedAgents.add(new AssignedAgent(null, audits.get(2002), primaryVar));
      }
      if (assignedAgents.stream().noneMatch(aa -> aa.getAudit().equals(audits.get(2003)) && aa.getVariable().equals(primaryVar))) {
        assignedAgents.add(new AssignedAgent(null, audits.get(2003), primaryVar));
      }
    }

    return assignedAgentRepo.saveAll(assignedAgents);
  }
}
