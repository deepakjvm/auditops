package com.adjectus.auditops.oyo.audit;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OyoAuditRepository extends JpaRepository<OyoAudit, Long> {
  Optional<OyoAudit> findByExternalAccessToken(String externalAccessToken);
}
