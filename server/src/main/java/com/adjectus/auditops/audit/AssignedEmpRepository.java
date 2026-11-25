package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload;

public interface AssignedEmpRepository extends JpaRepository<AssignedEmployee, Long> {
  // ScheduledService
  List<AssignedEmployee> findByAuditCompletedIsNull();

  AssignedEmployee findByAuditId(Long id);

  // AllocatedService
  List<AssignedEmployee> findByAuditIdIn(List<Long> id);

  List<AssignedEmployee> findByAudit(Audit audit);

  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"internalAuditor"})
  List<AssignedEmployee> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  @Query(
      """
      Select new com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload(
        ae.internalAuditor.id,
        ae.internalAuditor.name,
        Count(*) Filter (Where a.scheduledDate = Current_date),
        Count(*) Filter (Where a.completed Is Null),
        Count(*) Filter (Where a.completed Is Not Null),
        Count(*)
      )
      From AssignedEmployee ae
      Join ae.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail Or Lower(ae.internalAuditor.email) = :pmEmail)
      Group By ae.internalAuditor.id, ae.internalAuditor.name
      Order By Count(*) Desc
        """)
  List<InternalAuditorWorkload> getInternalAuditorWorkload(
      @Param("pmEmail") String pmEmail, Pageable pageable);

  default List<InternalAuditorWorkload> getInternalAuditorWorkload(Pageable pageable) {
    return getInternalAuditorWorkload((String) null, pageable);
  }

  @Query(
      """
      Select new com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload(
        ae.internalAuditor.id,
        ae.internalAuditor.name,
        Count(*) Filter (Where a.scheduledDate = Current_date),
        Count(*) Filter (Where a.completed Is Null And a.scheduledDate Between :from And :to),
        Count(*) Filter (Where a.completed Is Not Null And a.scheduledDate Between :from And :to),
        Count(*) Filter (Where a.scheduledDate Between :from And :to)
      )
      From AssignedEmployee ae
      Join ae.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail Or Lower(ae.internalAuditor.email) = :pmEmail)
      Group By ae.internalAuditor.id, ae.internalAuditor.name
      Order By Count(*) Filter (Where a.scheduledDate Between :from And :to) Desc
        """)
  List<InternalAuditorWorkload> getInternalAuditorWorkload(
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default List<InternalAuditorWorkload> getInternalAuditorWorkload(
      LocalDate from, LocalDate to, Pageable pageable) {
    return getInternalAuditorWorkload(from, to, null, pageable);
  }

  @Query(
      """
      SELECT ae FROM AssignedEmployee ae
      JOIN FETCH ae.internalAuditor ia
      JOIN FETCH ae.audit a
      LEFT JOIN FETCH a.store s
      LEFT JOIN FETCH s.city c
      LEFT JOIN FETCH s.brand b
      LEFT JOIN FETCH b.client cl
      LEFT JOIN FETCH a.proforma pi
      LEFT JOIN FETCH pi.projectManager pm
      WHERE a.cancelled IS NULL
        AND a.scheduledDate IS NOT NULL
        AND a.scheduledDate >= :searchStart
        AND a.scheduledDate <= :endDate
        AND (:isOyo IS NULL OR ia.isOyo = :isOyo)
        AND (:pmId IS NULL OR pm.id = :pmId)
      ORDER BY a.scheduledDate ASC
      """)
  List<AssignedEmployee> findAssignmentsForGantt(
      @Param("searchStart") LocalDate searchStart,
      @Param("endDate") LocalDate endDate,
      @Param("isOyo") Boolean isOyo,
      @Param("pmId") Long pmId);
}
