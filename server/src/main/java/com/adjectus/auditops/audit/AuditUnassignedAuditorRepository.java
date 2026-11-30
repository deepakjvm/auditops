package com.adjectus.auditops.audit;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditUnassignedAuditorRepository
    extends JpaRepository<AuditUnassignedAuditor, Long>,
        JpaSpecificationExecutor<AuditUnassignedAuditor> {

  Optional<AuditUnassignedAuditor> findByAuditIdAndInternalAuditorId(Long auditId, Long internalAuditorId);

  default Optional<AuditUnassignedAuditor> findByAuditIdAndEmployeeId(Long auditId, Long employeeId) {
    return findByAuditIdAndInternalAuditorId(auditId, employeeId);
  }

  @Query("SELECT u FROM AuditUnassignedAuditor u WHERE u.internalAuditor.id = :employeeId ORDER BY u.unassignedAt DESC")
  List<AuditUnassignedAuditor> findByEmployeeId(@Param("employeeId") Long employeeId);

  @Query(
      value =
          "SELECT a FROM AuditUnassignedAuditor u JOIN u.audit a "
              + "LEFT JOIN FETCH a.store s "
              + "LEFT JOIN FETCH s.brand b "
              + "LEFT JOIN FETCH b.client c "
              + "LEFT JOIN FETCH s.city ci "
              + "WHERE u.internalAuditor.id = :employeeId "
              + "AND a.id NOT IN (SELECT ae.audit.id FROM AssignedEmployee ae WHERE ae.internalAuditor.id = :employeeId) "
              + "ORDER BY u.unassignedAt DESC",
      countQuery =
          "SELECT COUNT(u) FROM AuditUnassignedAuditor u WHERE u.internalAuditor.id = :employeeId "
              + "AND u.audit.id NOT IN (SELECT ae.audit.id FROM AssignedEmployee ae WHERE ae.internalAuditor.id = :employeeId)")
  Page<Audit> findUnassignedAuditsForEmployee(@Param("employeeId") Long employeeId, Pageable pageable);

  @Query(
      "SELECT COUNT(DISTINCT u.audit.id) FROM AuditUnassignedAuditor u WHERE u.internalAuditor.id = :employeeId "
          + "AND u.audit.id NOT IN (SELECT ae.audit.id FROM AssignedEmployee ae WHERE ae.internalAuditor.id = :employeeId)")
  long countUnassignedAuditsForEmployee(@Param("employeeId") Long employeeId);
}
