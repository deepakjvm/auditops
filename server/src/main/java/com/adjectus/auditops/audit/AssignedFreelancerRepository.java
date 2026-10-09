package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.adjectus.auditops.freelancer.Freelancer;

@Repository
public interface AssignedFreelancerRepository extends JpaRepository<AssignedFreelancer, Long> {
  List<AssignedFreelancer> findByFreelancerInAndAuditCompletedIsNull(List<Freelancer> freelancers);

  List<AssignedFreelancer> findByAuditCompletedIsNull();

  List<AssignedFreelancer> findByAuditIn(List<Audit> audits);

  List<AssignedFreelancer> findByAudit(Audit audit);

  void deleteByAudit(Audit audit);
}
