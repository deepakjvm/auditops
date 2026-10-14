package com.adjectus.auditops.internalauditor;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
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
public class InternalAuditor extends Employee {
  private String location;
  private String vehicle;
}
