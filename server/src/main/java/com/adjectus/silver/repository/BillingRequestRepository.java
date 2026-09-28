package com.adjectus.silver.repository;

import com.adjectus.silver.entity.BillingRequest;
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

  @Query("SELECT b FROM BillingRequest b LEFT JOIN FETCH b.items WHERE b.audit.id = :auditId")
  Optional<BillingRequest> findByAuditIdWithItems(@Param("auditId") Long auditId);

  @Query("SELECT b FROM BillingRequest b WHERE b.audit.id IN :auditIds")
  List<BillingRequest> findByAuditIdIn(@Param("auditIds") Collection<Long> auditIds);

  @Query("SELECT DISTINCT b FROM BillingRequest b LEFT JOIN FETCH b.items WHERE b.audit.id IN :auditIds")
  List<BillingRequest> findByAuditIdInWithItems(@Param("auditIds") Collection<Long> auditIds);

  List<BillingRequest> findByEmployeeId(Long employeeId);

  List<BillingRequest> findByVariableId(Long variableId);
}
