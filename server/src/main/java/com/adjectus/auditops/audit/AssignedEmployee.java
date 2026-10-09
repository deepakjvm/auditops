package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.employee.Employee;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "assigned_employees")
public class AssignedEmployee {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id")
  private Audit audit;

  @ManyToOne
  @JoinColumn(name = "employee_id")
  private Employee employee;

  @Column(name = "reached_selfie_url")
  private String reachedSelfieUrl;

  @Column(name = "reached_at")
  private LocalDateTime reachedAt;

  @Column(name = "leaving_selfie_url")
  private String leavingSelfieUrl;

  @Column(name = "leaving_at")
  private LocalDateTime leavingAt;

  public AssignedEmployee(Long id, Audit audit, Employee employee) {
    this(id, audit, employee, null, null, null, null);
  }
}
