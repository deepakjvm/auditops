package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.repository.ProjectMgrRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
public class ProjectMgrSeeder {
  private final ProjectMgrRepository projectMgrRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(5));

  public ProjectMgrSeeder(ProjectMgrRepository projectMgrRepository) {
    this.projectMgrRepo = projectMgrRepository;
  }

  public List<ProjectManager> seed(int count) {
    List<ProjectManager> projectMgrs = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      ProjectManager projectMgr = new ProjectManager();
      projectMgr.setName(faker.name().fullName());
      projectMgrs.add(projectMgr);
    }
    return projectMgrRepo.saveAll(projectMgrs);
  }
}
