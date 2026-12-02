package com.adjectus.auditops.internalauditor.dto;

import com.adjectus.auditops.internalauditor.InternalAuditor;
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
public class InternalAuditorResponse {
  private Long id;
  private String name;
  private String employeeCode;
  private String phoneNum;
  private String email;
  private String role;
  private String avatar;
  private String location;
  private String vehicle;
  private Boolean active;
  private Boolean isOyo;
  private Boolean isProjectManager;
  private Boolean hasOngoingAudits;
  private Boolean auditingThatDay;

  public static InternalAuditorResponse from(InternalAuditor ia, boolean hasOngoingAudits) {
    if (ia == null) return null;
    return InternalAuditorResponse.builder()
        .id(ia.getId())
        .name(ia.getName())
        .employeeCode(ia.getEmployeeCode())
        .phoneNum(ia.getPhoneNum())
        .email(ia.getEmail())
        .role("ROLE_AUDITOR")
        .avatar(ia.getAvatar())
        .location(ia.getLocation())
        .vehicle(ia.getVehicle())
        .active(ia.getActive())
        .isOyo(ia.getIsOyo())
        .isProjectManager(ia.getIsProjectManager())
        .hasOngoingAudits(hasOngoingAudits)
        .auditingThatDay(ia.getAuditingThatDay())
        .build();
  }
}
