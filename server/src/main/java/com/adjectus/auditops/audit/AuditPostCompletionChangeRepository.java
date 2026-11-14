package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditPostCompletionChangeRepository
    extends JpaRepository<AuditPostCompletionChange, Long>,
        JpaSpecificationExecutor<AuditPostCompletionChange> {

  @Query("SELECT c FROM AuditPostCompletionChange c WHERE c.audit.id = :auditId ORDER BY c.changedAt DESC")
  List<AuditPostCompletionChange> findByAuditIdOrderByChangedAtDesc(@Param("auditId") Long auditId);

  @Query("SELECT c FROM AuditPostCompletionChange c ORDER BY c.changedAt DESC")
  Page<AuditPostCompletionChange> findAllOrderByChangedAtDesc(Pageable pageable);
}
