package com.adjectus.silver.repository;

import com.adjectus.silver.entity.ProjectManager;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMgrRepository extends JpaRepository<ProjectManager, Long> {
  List<ProjectManager> findByIdIn(List<Long> ids);

  Optional<ProjectManager> findByEmail(String email);

  Optional<ProjectManager> findByEmailIgnoreCase(String email);
}
