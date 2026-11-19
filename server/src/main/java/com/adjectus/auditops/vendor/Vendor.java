package com.adjectus.auditops.vendor;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "vendors")
public class Vendor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;
  private String agreementUrl;
  private String commercialUrl;

  @jakarta.persistence.Column(name = "fee")
  private Integer fee;

  @jakarta.persistence.Column(name = "day_fee")
  private Integer dayFee;

  @jakarta.persistence.Column(name = "night_fee")
  private Integer nightFee;

  @jakarta.persistence.Column(name = "active", nullable = false)
  private Boolean active = true;

  @jakarta.persistence.Column(name = "is_oyo", nullable = false)
  private Boolean isOyo = false;

  private LocalDateTime createdAt = LocalDateTime.now();
  private String createdByName;
  private String createdByEmail;

  @Transient
  @JsonProperty("hasCompletedAudits")
  private Boolean hasCompletedAudits;

  @Transient
  @JsonProperty("hasOngoingAudits")
  private Boolean hasOngoingAudits = false;

  @Transient
  @JsonProperty("lastUsedForAuditingDate")
  private LocalDate lastUsedForAuditingDate;

  @PrePersist
  public void prePersist() {
    if (this.createdAt == null) {
      this.createdAt = LocalDateTime.now();
    }
  }

  public Integer getDayFee() {
    return dayFee != null ? dayFee : fee;
  }

  public void setDayFee(Integer dayFee) {
    this.dayFee = dayFee;
    if (this.fee == null) {
      this.fee = dayFee;
    }
  }

  public void setFee(Integer fee) {
    this.fee = fee;
    if (this.dayFee == null) {
      this.dayFee = fee;
    }
  }

  @OneToMany(
      mappedBy = "vendor",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.EAGER)
  @JsonIgnoreProperties("vendor")
  private List<Variable> variables = new ArrayList<>();

  public Vendor(Long id, String name) {
    this.id = id;
    this.name = name;
    this.variables = new ArrayList<>();
    this.createdAt = LocalDateTime.now();
  }

  public Vendor(Long id, String name, String phoneNum) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.variables = new ArrayList<>();
    this.createdAt = LocalDateTime.now();
  }

  public Vendor(Long id, String name, List<Variable> variables) {
    this.id = id;
    this.name = name;
    this.variables = variables != null ? variables : new ArrayList<>();
    this.createdAt = LocalDateTime.now();
  }
}
