package com.adjectus.auditops.vendor;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "variables")
public class Variable {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;

  @ManyToOne
  @JoinColumn(name = "vendor_id")
  @JsonIgnoreProperties("variables")
  private Vendor vendor;

  private String email;
  @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
  private String password;
  private String role;
  private String avatar;
  private String location;

  @jakarta.persistence.Transient
  @JsonProperty("hasCompletedAudits")
  private Boolean hasCompletedAudits;

  @jakarta.persistence.Transient
  @JsonProperty("auditingThatDay")
  private Boolean auditingThatDay;

  public Variable(Long id, String name, String phoneNum, Vendor vendor) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.vendor = vendor;
    this.role = "ROLE_AUDITOR";
  }

  @jakarta.persistence.Transient
  @JsonProperty("vendorId")
  public Long getVendorId() {
    return vendor != null ? vendor.getId() : null;
  }
}
