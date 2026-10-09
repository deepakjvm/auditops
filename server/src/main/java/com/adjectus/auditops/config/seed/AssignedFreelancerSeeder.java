package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.freelancer.Freelancer;

@Component
public class AssignedFreelancerSeeder {
  private final AssignedFreelancerRepository assignedFreelancerRepo;

  public AssignedFreelancerSeeder(AssignedFreelancerRepository assignedFreelancerRepository) {
    this.assignedFreelancerRepo = assignedFreelancerRepository;
  }

  public List<AssignedFreelancer> seed(List<Audit> audits, List<Freelancer> freelancers) {
    if (freelancers == null || freelancers.isEmpty() || audits == null || audits.isEmpty()) {
      return List.of();
    }

    List<AssignedFreelancer> assignedList = new ArrayList<>();
    // Assign freelancers to some completed audits (indices 100 to 200)
    for (int i = 100; i < Math.min(200, audits.size()); i++) {
      AssignedFreelancer af = new AssignedFreelancer();
      af.setAudit(audits.get(i));
      af.setFreelancer(freelancers.get(ThreadLocalRandom.current().nextInt(freelancers.size())));
      assignedList.add(af);
    }

    // Assign freelancers to some allocated audits (indices 2100 to 2200)
    for (int i = 2100; i < Math.min(2200, audits.size()); i++) {
      AssignedFreelancer af = new AssignedFreelancer();
      af.setAudit(audits.get(i));
      af.setFreelancer(freelancers.get(ThreadLocalRandom.current().nextInt(freelancers.size())));
      assignedList.add(af);
    }

    if (audits.size() >= 2500) {
      Freelancer primaryFreelancer = freelancers.get(0);
      assignedList.add(new AssignedFreelancer(null, audits.get(2000), primaryFreelancer));
    }

    return assignedFreelancerRepo.saveAll(assignedList);
  }
}
