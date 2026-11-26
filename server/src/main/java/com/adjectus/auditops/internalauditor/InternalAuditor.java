package com.adjectus.auditops.internalauditor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.common.entity.Employee;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "internal_auditors")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class InternalAuditor extends Employee {
  private String location;
  private String vehicle;

  @Column(name = "active", nullable = false)
  private Boolean active = true;

  @Column(name = "is_oyo", nullable = false)
  private Boolean isOyo = false;

  @Column(name = "is_project_manager", nullable = false)
  private Boolean isProjectManager = false;

  @Transient
  @JsonProperty("hasOngoingAudits")
  private Boolean hasOngoingAudits = false;
}
