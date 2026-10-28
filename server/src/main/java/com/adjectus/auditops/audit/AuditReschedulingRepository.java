package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditReschedulingRepository
    extends JpaRepository<AuditRescheduling, Long>,
        JpaSpecificationExecutor<AuditRescheduling> {

  @Query("SELECT r FROM AuditRescheduling r WHERE r.audit.id = :auditId ORDER BY r.rescheduledAt DESC")
  List<AuditRescheduling> findByAuditIdOrderByRescheduledAtDesc(@Param("auditId") Long auditId);
}
