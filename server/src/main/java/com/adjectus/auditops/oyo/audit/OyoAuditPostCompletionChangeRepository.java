package com.adjectus.auditops.oyo.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OyoAuditPostCompletionChangeRepository
    extends JpaRepository<OyoAuditPostCompletionChange, Long> {
  List<OyoAuditPostCompletionChange> findByAuditId(Long auditId);
}
