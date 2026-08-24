package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.ProjectManager;

public interface ProjectMgrRepository extends JpaRepository<ProjectManager, Long> {
  List<ProjectManager> findAllByIdIn(List<Long> ids);
}
