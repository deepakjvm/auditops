package com.adjectus.auditops.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProjectMgrRepository
    extends JpaRepository<ProjectManager, Long>, JpaSpecificationExecutor<ProjectManager> {
  List<ProjectManager> findByIdIn(List<Long> ids);

  Optional<ProjectManager> findByEmail(String email);

  Optional<ProjectManager> findByEmailIgnoreCase(String email);

  List<ProjectManager> findByActive(Boolean active);
}
