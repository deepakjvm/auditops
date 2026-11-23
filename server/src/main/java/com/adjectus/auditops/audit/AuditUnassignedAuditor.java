package com.adjectus.auditops.audit;

import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(
    name = "audit_unassigned_auditors",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uq_audit_unassigned_auditor",
          columnNames = {"audit_id", "internal_auditor_id"})
    })
public class AuditUnassignedAuditor {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "audit_id", nullable = false)
  @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
  @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "assignedEmployees", "assignedVendors", "assignedVars", "assignedFreelancers"})
  private Audit audit;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "internal_auditor_id", nullable = false)
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private InternalAuditor internalAuditor;

  @Column(name = "unassigned_at", nullable = false)
  private LocalDateTime unassignedAt = LocalDateTime.now();

  @Column(name = "unassigned_by_name")
  private String unassignedByName;

  @Column(name = "unassigned_by_email")
  private String unassignedByEmail;

  @PrePersist
  public void prePersist() {
    if (this.unassignedAt == null) {
      this.unassignedAt = LocalDateTime.now();
    }
  }

  public InternalAuditor getEmployee() {
    return internalAuditor;
  }

  public void setEmployee(InternalAuditor internalAuditor) {
    this.internalAuditor = internalAuditor;
  }
}
