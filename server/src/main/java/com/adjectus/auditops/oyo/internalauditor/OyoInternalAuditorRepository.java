package com.adjectus.auditops.oyo.internalauditor;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OyoInternalAuditorRepository extends JpaRepository<OyoInternalAuditor, Long> {
  Optional<OyoInternalAuditor> findByEmailIgnoreCase(String email);
  List<OyoInternalAuditor> findByActiveTrue();
}
