package com.adjectus.auditops.oyo.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AssignedOyoAuditorRepository extends JpaRepository<AssignedOyoAuditor, Long> {
  List<AssignedOyoAuditor> findByAuditId(Long auditId);
  List<AssignedOyoAuditor> findByAuditorId(Long auditorId);
}
