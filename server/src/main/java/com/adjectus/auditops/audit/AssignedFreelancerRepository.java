package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.dto.FreelancerWorkload;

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

  @Query(
      """
      Select new com.adjectus.auditops.freelancer.dto.FreelancerWorkload(
        af.freelancer.id,
        af.freelancer.name,
        Count(*) Filter (Where a.completed Is Null),
        Count(*) Filter (Where a.completed Is Not Null),
        Count(*)
      )
      From AssignedFreelancer af
      Join af.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail Or Lower(af.freelancer.email) = :pmEmail)
      Group By af.freelancer.id, af.freelancer.name
      Order By Count(*) Desc
        """)
  List<FreelancerWorkload> getFreelancerWorkload(
      @Param("pmEmail") String pmEmail, Pageable pageable);

  default List<FreelancerWorkload> getFreelancerWorkload(Pageable pageable) {
    return getFreelancerWorkload((String) null, pageable);
  }

  @Query(
      """
      Select new com.adjectus.auditops.freelancer.dto.FreelancerWorkload(
        af.freelancer.id,
        af.freelancer.name,
        Count(*) Filter (Where a.completed Is Null And a.scheduledDate Between :from And :to),
        Count(*) Filter (Where a.completed Is Not Null And a.scheduledDate Between :from And :to),
        Count(*) Filter (Where a.scheduledDate Between :from And :to)
      )
      From AssignedFreelancer af
      Join af.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail Or Lower(af.freelancer.email) = :pmEmail)
      Group By af.freelancer.id, af.freelancer.name
      Order By Count(*) Filter (Where a.scheduledDate Between :from And :to) Desc
        """)
  List<FreelancerWorkload> getFreelancerWorkload(
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default List<FreelancerWorkload> getFreelancerWorkload(
      LocalDate from, LocalDate to, Pageable pageable) {
    return getFreelancerWorkload(from, to, null, pageable);
  }
}

