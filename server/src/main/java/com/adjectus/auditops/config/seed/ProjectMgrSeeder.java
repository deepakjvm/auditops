package com.adjectus.auditops.config.seed;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;

@Component
@RequiredArgsConstructor
public class ProjectMgrSeeder {
  private final ProjectMgrRepository projectMgrRepo;
  private final PasswordEncoder passwordEncoder;

  public List<ProjectManager> seed() {
    List<ProjectManager> projectMgrs =
        List.of(
            createProjectManager(
                "Demo Business Head 2", "EMP0002", "9000000002", "bh2@example.com", null),
            createProjectManager(
                "Demo PM 1", "EMP0011", "9000000011", "pm1@example.com", null),
            createProjectManager(
                "Demo PM 2", "EMP0012", "9000000012", "pm2@example.com", null),
            createProjectManager(
                "Demo PM 3", "EMP0013", "9000000013", "pm3@example.com", null));

    return projectMgrRepo.saveAll(projectMgrs);
  }

  public List<ProjectManager> seed(int count) {
    return seed();
  }

  private ProjectManager createProjectManager(
      String name, String employeeCode, String phoneNum, String email, String password) {
    ProjectManager pm = new ProjectManager();
    pm.setName(name);
    pm.setEmployeeCode(employeeCode);
    pm.setPhoneNum(phoneNum);
    pm.setEmail(email);
    pm.setPassword(password);
    pm.setRole("ROLE_PROJECT_MANAGER");
    return pm;
  }
}
