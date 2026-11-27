package com.adjectus.auditops.oyo.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OyoAuditSelfieRepository extends JpaRepository<OyoAuditSelfie, Long> {
  List<OyoAuditSelfie> findByAuditId(Long auditId);

  List<OyoAuditSelfie> findByStoragePurgedFalseAndCapturedAtBefore(java.time.LocalDateTime cutoff);
}
