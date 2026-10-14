package com.adjectus.auditops.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessHeadRepository extends JpaRepository<BusinessHead, Long> {
  Optional<BusinessHead> findByEmailIgnoreCase(String email);

  boolean existsByEmailIgnoreCase(String email);
}
