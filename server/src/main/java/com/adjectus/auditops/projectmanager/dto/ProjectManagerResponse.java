package com.adjectus.auditops.projectmanager.dto;

import com.adjectus.auditops.auth.ProjectManager;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectManagerResponse {
  private Long id;
  private String name;
  private String employeeCode;
  private String phoneNum;
  private String email;
  private String role;
  private String avatar;
  private Boolean active;
  private Boolean isOyo;
  private Boolean hasOngoingAudits;
  private Boolean auditingThatDay;

  public static ProjectManagerResponse from(ProjectManager pm, boolean hasOngoingAudits) {
    if (pm == null) return null;
    return ProjectManagerResponse.builder()
        .id(pm.getId())
        .name(pm.getName())
        .employeeCode(pm.getEmployeeCode())
        .phoneNum(pm.getPhoneNum())
        .email(pm.getEmail())
        .role("ROLE_PROJECT_MANAGER")
        .avatar(pm.getAvatar())
        .active(pm.getActive())
        .isOyo(pm.getIsOyo())
        .hasOngoingAudits(hasOngoingAudits)
        .auditingThatDay(pm.getAuditingThatDay())
        .build();
  }
}
