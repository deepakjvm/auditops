package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.repository.ProjectMgrRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class ProjectMgrSeeder {
  private final ProjectMgrRepository projectMgrRepo;
  private final PasswordEncoder passwordEncoder;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(5));

  public ProjectMgrSeeder(
      ProjectMgrRepository projectMgrRepository, PasswordEncoder passwordEncoder) {
    this.projectMgrRepo = projectMgrRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<ProjectManager> seed(int count) {
    List<ProjectManager> projectMgrs = new ArrayList<>();
    String defaultPassword = passwordEncoder.encode("password");

    // Seed dedicated administrator account
    ProjectManager admin = new ProjectManager();
    admin.setName("Admin");
    admin.setEmail("admin@adjectus.com");
    admin.setPassword(defaultPassword);
    admin.setRole("ROLE_ADMIN");
    projectMgrs.add(admin);

    // Seed dedicated primary dev account
    ProjectManager primaryPm = new ProjectManager();
    primaryPm.setName("Jane Doe");
    primaryPm.setEmail("pm@adjectus.com");
    primaryPm.setPassword(defaultPassword);
    primaryPm.setRole("ROLE_PROJECT_MANAGER");
    projectMgrs.add(primaryPm);

    for (int i = 1; i < count; i++) {
      ProjectManager projectMgr = new ProjectManager();
      String name = faker.name().fullName();
      projectMgr.setName(name);
      String sanitized = name.toLowerCase().replaceAll("[^a-z0-9]", "");
      projectMgr.setEmail(sanitized + "@adjectus.com");
      projectMgr.setPassword(defaultPassword);
      projectMgr.setRole("ROLE_PROJECT_MANAGER");
      projectMgrs.add(projectMgr);
    }
    return projectMgrRepo.saveAll(projectMgrs);
  }
}
