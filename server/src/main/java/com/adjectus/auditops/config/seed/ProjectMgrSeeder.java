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
        SeedEmployeesLoader.load().projectManagers().stream()
            .map(
                pm ->
                    createProjectManager(
                        pm.name(), pm.employeeCode(), pm.phoneNum(), pm.email(), null, pm.isOyo()))
            .toList();
    if (projectMgrs.isEmpty()) {
      return List.of();
    }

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
    pm.setIsOyo(isOyo);
    return pm;
  }
}
