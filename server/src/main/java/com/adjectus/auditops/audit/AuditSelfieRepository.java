package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditSelfieRepository extends JpaRepository<AuditSelfie, Long> {
  List<AuditSelfie> findByAuditOrderByCreatedAtAsc(Audit audit);

  List<AuditSelfie> findByAuditIdOrderByCreatedAtAsc(Long auditId);

  List<AuditSelfie> findByAuditIdAndTypeOrderByCreatedAtAsc(Long auditId, String type);

  long countByAuditIdAndType(Long auditId, String type);

  long countByAuditId(Long auditId);

  List<AuditSelfie> findByStoragePurgedFalseAndCreatedAtBefore(java.time.LocalDateTime cutoff);

  List<AuditSelfie> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  void deleteByAuditId(Long auditId);
}
