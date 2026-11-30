package com.adjectus.auditops.freelancer.dto;

import java.time.LocalDateTime;
import com.adjectus.auditops.freelancer.Freelancer;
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
public class FreelancerResponse {
  private Long id;
  private String name;
  private String phoneNum;
  private String email;
  private String role;
  private String avatar;
  private String location;
  private Integer fee;
  private Boolean active;
  private Boolean isOyo;
  private LocalDateTime createdAt;
  private String createdByName;
  private String createdByEmail;
  private Boolean hasCompletedAudits;
  private Boolean hasOngoingAudits;
  private Boolean auditingThatDay;

  public static FreelancerResponse from(
      Freelancer fl,
      boolean hasOngoingAudits,
      Boolean hasCompletedAudits) {
    if (fl == null) return null;
    return FreelancerResponse.builder()
        .id(fl.getId())
        .name(fl.getName())
        .phoneNum(fl.getPhoneNum())
        .email(fl.getEmail())
        .role(fl.getRole())
        .avatar(fl.getAvatar())
        .location(fl.getLocation())
        .fee(fl.getFee())
        .active(fl.getActive())
        .isOyo(fl.getIsOyo())
        .createdAt(fl.getCreatedAt())
        .createdByName(fl.getCreatedByName())
        .createdByEmail(fl.getCreatedByEmail())
        .hasCompletedAudits(hasCompletedAudits)
        .hasOngoingAudits(hasOngoingAudits)
        .auditingThatDay(fl.getAuditingThatDay())
        .build();
  }

  public static FreelancerResponse from(Freelancer fl, boolean hasOngoingAudits) {
    if (fl == null) return null;
    return from(fl, hasOngoingAudits, fl.getHasCompletedAudits());
  }

  public static FreelancerResponse from(Freelancer fl) {
    if (fl == null) return null;
    return from(fl, false);
  }
}
