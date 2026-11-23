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
                "Demo PM 1", "EMP0011", "9000000011", "pm1@example.com", null),
            createProjectManager(
                "Demo PM 2", "EMP0012", "9000000012", "pm2@example.com", null),
            createProjectManager(
                "Demo PM 3", "EMP0013", "9000000013", "pm3@example.com", null),
            createProjectManager(
                "Demo PM 4", "EMP0014", "9000000014", "pm4@example.com", null, true),
            createProjectManager(
                "Demo PM 5", "EMP0015", "9000000015", "pm5@example.com", null, true),
            createProjectManager(
                "Demo PM 6", "EMP0016", "9000000016", "pm6@example.com", null, true),
            createProjectManager(
                "Demo PM 7", "EMP0017", "9000000017", "pm7@example.com", null, true),
            createProjectManager(
                "Demo PM 8", "EMP0018", "9000000018", "pm8@example.com", null, true),
            createProjectManager(
                "Demo PM 9", "EMP0019", "9000000019", "pm9@example.com", null, true));

    List<ProjectManager> toSave =
        projectMgrs.stream()
            .map(
                pm ->
                    projectMgrRepo
                        .findByEmailIgnoreCase(pm.getEmail())
                        .map(
                            existing -> {
                              existing.setName(pm.getName());
                              existing.setEmployeeCode(pm.getEmployeeCode());
                              existing.setPhoneNum(pm.getPhoneNum());
                              existing.setIsOyo(pm.getIsOyo());
                              return existing;
                            })
                        .orElse(pm))
            .toList();

    return projectMgrRepo.saveAll(toSave);
  }

  public List<ProjectManager> seed(int count) {
    return seed();
  }

  public List<ProjectManager> seedFake(int count) {
    String defaultPassword = passwordEncoder.encode("password");
    List<ProjectManager> fakePms =
        List.of(
            createProjectManager(
                "Rohan Verma", "ADJ9001", "9811001101", "rohan.v@adjectus.com", defaultPassword),
            createProjectManager(
                "Priya Sharma", "ADJ9002", "9811001102", "priya.s@adjectus.com", defaultPassword),
            createProjectManager(
                "Amit Patel", "ADJ9003", "9811001103", "amit.p@adjectus.com", defaultPassword, true));

    List<ProjectManager> toSave =
        fakePms.subList(0, Math.min(count, fakePms.size())).stream()
            .map(
                pm ->
                    projectMgrRepo
                        .findByEmailIgnoreCase(pm.getEmail())
                        .map(
                            existing -> {
                              existing.setName(pm.getName());
                              existing.setEmployeeCode(pm.getEmployeeCode());
                              existing.setPhoneNum(pm.getPhoneNum());
                              existing.setIsOyo(pm.getIsOyo());
                              return existing;
                            })
                        .orElse(pm))
            .toList();

    return projectMgrRepo.saveAll(toSave);
  }

  private ProjectManager createProjectManager(
      String name, String employeeCode, String phoneNum, String email, String password) {
    return createProjectManager(name, employeeCode, phoneNum, email, password, false);
  }

  private ProjectManager createProjectManager(
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      boolean isOyo) {
    ProjectManager pm = new ProjectManager();
    pm.setName(name);
    pm.setEmployeeCode(employeeCode);
    pm.setPhoneNum(phoneNum);
    pm.setEmail(email);
    pm.setPassword(password);
    pm.setRole("ROLE_PROJECT_MANAGER");
    pm.setIsOyo(isOyo);
    return pm;
  }
}
