package com.adjectus.auditops.billing;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BillingRequestRepository
    extends JpaRepository<BillingRequest, Long>, JpaSpecificationExecutor<BillingRequest> {

  Optional<BillingRequest> findByAuditId(Long auditId);

  boolean existsByAuditId(Long auditId);

  @Query("SELECT b FROM BillingRequest b LEFT JOIN FETCH b.items WHERE b.id = :id")
  Optional<BillingRequest> findByIdWithItems(@Param("id") Long id);

  @Query("SELECT b FROM BillingRequest b LEFT JOIN FETCH b.items WHERE b.audit.id = :auditId")
  Optional<BillingRequest> findByAuditIdWithItems(@Param("auditId") Long auditId);

  @Query(
      "SELECT DISTINCT b FROM BillingRequest b LEFT JOIN b.audits a LEFT JOIN FETCH b.items "
          + "WHERE b.audit.id = :auditId OR a.id = :auditId")
  Optional<BillingRequest> findByAnyAuditIdWithItems(@Param("auditId") Long auditId);

  @Query("SELECT b FROM BillingRequest b WHERE b.audit.id IN :auditIds")
  List<BillingRequest> findByAuditIdIn(@Param("auditIds") Collection<Long> auditIds);

  @Query(
      "SELECT DISTINCT b FROM BillingRequest b LEFT JOIN b.audits a "
          + "WHERE b.audit.id IN :auditIds OR a.id IN :auditIds")
  List<BillingRequest> findByAnyAuditIdIn(@Param("auditIds") Collection<Long> auditIds);

  @Query("SELECT DISTINCT b FROM BillingRequest b LEFT JOIN FETCH b.items WHERE b.audit.id IN :auditIds")
  List<BillingRequest> findByAuditIdInWithItems(@Param("auditIds") Collection<Long> auditIds);

  @Query(
      "SELECT DISTINCT b FROM BillingRequest b LEFT JOIN b.audits a LEFT JOIN FETCH b.items "
          + "WHERE b.audit.id IN :auditIds OR a.id IN :auditIds")
  List<BillingRequest> findByAnyAuditIdInWithItems(@Param("auditIds") Collection<Long> auditIds);

  List<BillingRequest> findByInternalAuditorId(Long internalAuditorId);

  default List<BillingRequest> findByEmployeeId(Long employeeId) {
    return findByInternalAuditorId(employeeId);
  }

  List<BillingRequest> findByVariableId(Long variableId);

  @Query(
      "SELECT DISTINCT b FROM BillingRequest b LEFT JOIN b.audits a "
          + "WHERE UPPER(b.status) IN :statuses AND ("
          + "b.internalAuditor.id = :empId "
          + "OR EXISTS (SELECT 1 FROM AssignedEmployee ae WHERE ae.audit = b.audit AND ae.internalAuditor.id = :empId) "
          + "OR EXISTS (SELECT 1 FROM AssignedEmployee ae2 WHERE ae2.audit = a AND ae2.internalAuditor.id = :empId))")
  List<BillingRequest> findByEmployeeIdAndStatusIn(
      @Param("empId") Long empId, @Param("statuses") Collection<String> statuses);

  @Query(
      "SELECT DISTINCT b FROM BillingRequest b LEFT JOIN b.audits a "
          + "WHERE UPPER(b.status) IN :statuses AND ("
          + "b.variable.id = :varId "
          + "OR EXISTS (SELECT 1 FROM AssignedAgent av WHERE av.audit = b.audit AND av.variable.id = :varId) "
          + "OR EXISTS (SELECT 1 FROM AssignedAgent av2 WHERE av2.audit = a AND av2.variable.id = :varId))")
  List<BillingRequest> findByVariableIdAndStatusIn(
      @Param("varId") Long varId, @Param("statuses") Collection<String> statuses);
}
