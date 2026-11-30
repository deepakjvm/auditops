package com.adjectus.auditops.vendor.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.Vendor;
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
public class VendorResponse {
  private Long id;
  private String name;
  private String phoneNum;
  private String agreementUrl;
  private String commercialUrl;
  private Integer fee;
  private Integer dayFee;
  private Integer nightFee;
  private Boolean active;
  private Boolean isOyo;
  private LocalDateTime createdAt;
  private String createdByName;
  private String createdByEmail;
  private List<Variable> variables;
  private Boolean hasCompletedAudits;
  private Boolean hasOngoingAudits;
  private LocalDate lastUsedForAuditingDate;

  public static VendorResponse from(
      Vendor v,
      boolean hasOngoingAudits,
      Boolean hasCompletedAudits,
      LocalDate lastUsedForAuditingDate) {
    if (v == null) return null;
    return VendorResponse.builder()
        .id(v.getId())
        .name(v.getName())
        .phoneNum(v.getPhoneNum())
        .agreementUrl(v.getAgreementUrl())
        .commercialUrl(v.getCommercialUrl())
        .fee(v.getFee())
        .dayFee(v.getDayFee())
        .nightFee(v.getNightFee())
        .active(v.getActive())
        .isOyo(v.getIsOyo())
        .createdAt(v.getCreatedAt())
        .createdByName(v.getCreatedByName())
        .createdByEmail(v.getCreatedByEmail())
        .variables(v.getVariables())
        .hasCompletedAudits(hasCompletedAudits)
        .hasOngoingAudits(hasOngoingAudits)
        .lastUsedForAuditingDate(lastUsedForAuditingDate)
        .build();
  }

  public static VendorResponse from(Vendor v, boolean hasOngoingAudits) {
    if (v == null) return null;
    return from(
        v,
        hasOngoingAudits,
        v.getHasCompletedAudits(),
        v.getLastUsedForAuditingDate());
  }

  public static VendorResponse from(Vendor v) {
    if (v == null) return null;
    return from(v, false);
  }
}
