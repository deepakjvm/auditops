package com.adjectus.silver.repository;

import com.adjectus.silver.entity.ProjectManager;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMgrRepository extends JpaRepository<ProjectManager, Long> {
  List<ProjectManager> findByIdIn(List<Long> ids);
}
