package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.adjectus.auditops.freelancer.Freelancer;

@Repository
public interface AssignedFreelancerRepository extends JpaRepository<AssignedFreelancer, Long> {
  List<AssignedFreelancer> findByFreelancerInAndAuditCompletedIsNull(List<Freelancer> freelancers);

  List<AssignedFreelancer> findByAuditCompletedIsNull();

  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"freelancer"})
  List<AssignedFreelancer> findByAuditIn(List<Audit> audits);

  List<AssignedFreelancer> findByAudit(Audit audit);

  void deleteByAudit(Audit audit);

  @Query(
      "SELECT COUNT(af) > 0 FROM AssignedFreelancer af WHERE af.freelancer.id = :freelancerId AND af.audit.completed IS NOT NULL")
  boolean hasCompletedAudits(@Param("freelancerId") Long freelancerId);

  @Query(
      "SELECT DISTINCT af.freelancer.id FROM AssignedFreelancer af WHERE af.audit.completed IS NOT NULL")
  List<Long> findFreelancerIdsWithCompletedAudits();
}
