package com.adjectus.auditops.oyo.internalauditor;

import com.adjectus.auditops.common.entity.Employee;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "oyo_internal_auditors")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class OyoInternalAuditor extends Employee {
  private String location;
  private String vehicle;

  @Column(name = "active", nullable = false)
  private Boolean active = true;
}
