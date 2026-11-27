package com.adjectus.auditops.audit;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditQcMediaRepository extends JpaRepository<AuditQcMedia, Long> {
  List<AuditQcMedia> findByAuditOrderByCreatedAtAsc(Audit audit);

  List<AuditQcMedia> findByAuditIdOrderByCreatedAtAsc(Long auditId);

  List<AuditQcMedia> findByAuditIdAndMediaTypeOrderByCreatedAtAsc(Long auditId, String mediaType);

  long countByAuditId(Long auditId);

  long countByAuditIdAndMediaType(Long auditId, String mediaType);

  long countByAuditIdAndMediaTypeAndStoragePurgedFalse(Long auditId, String mediaType);

  List<AuditQcMedia> findByMediaTypeAndStoragePurgedFalseAndCreatedAtBefore(
      String mediaType, java.time.LocalDateTime cutoff);

  Optional<AuditQcMedia> findFirstByAuditIdAndMediaType(Long auditId, String mediaType);

  void deleteByAudit(Audit audit);

  void deleteByAuditId(Long auditId);
}
