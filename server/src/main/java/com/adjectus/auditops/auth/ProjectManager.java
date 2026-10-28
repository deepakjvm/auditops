package com.adjectus.auditops.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.common.entity.Employee;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "project_managers")
public class ProjectManager extends Employee {
  @Column(name = "active", nullable = false)
  private Boolean active = true;

  @Column(name = "is_oyo", nullable = false)
  private Boolean isOyo = false;

  @Transient
  @JsonProperty("hasOngoingAudits")
  private Boolean hasOngoingAudits = false;
}
