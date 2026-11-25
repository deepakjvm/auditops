package com.adjectus.auditops.internalauditor;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InternalAuditorRepository
    extends JpaRepository<InternalAuditor, Long>, JpaSpecificationExecutor<InternalAuditor> {
  List<InternalAuditor> findByIdIn(List<Long> ids);

  Optional<InternalAuditor> findByNameIgnoreCase(String name);

  Optional<InternalAuditor> findByEmailIgnoreCase(String email);

  Optional<InternalAuditor> findByEmail(String email);

  Page<InternalAuditor>
      findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCaseOrEmployeeCodeContainingIgnoreCaseOrLocationContainingIgnoreCase(
          String name, String phoneNum, String employeeCode, String location, Pageable pageable);

  List<InternalAuditor> findByIsOyoAndActive(Boolean isOyo, Boolean active, org.springframework.data.domain.Sort sort);

  List<InternalAuditor> findByActive(Boolean active, org.springframework.data.domain.Sort sort);
}
