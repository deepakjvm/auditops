package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.internalauditor.InternalAuditor;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(
    name = "assigned_employees",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uq_assigned_employees_audit_internal_auditor",
          columnNames = {"audit_id", "internal_auditor_id"})
    })
public class AssignedEmployee {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id")
  private Audit audit;

  @ManyToOne
  @JoinColumn(name = "internal_auditor_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private InternalAuditor internalAuditor;

  private String reachedSelfieUrl;

  private LocalDateTime reachedAt;

  private String leavingSelfieUrl;

  private LocalDateTime leavingAt;

  public AssignedEmployee(Long id, Audit audit, InternalAuditor internalAuditor) {
    this(id, audit, internalAuditor, null, null, null, null);
  }

  @JsonProperty("employee")
  public InternalAuditor getEmployee() {
    if (this.internalAuditor != null) {
      try {
        org.hibernate.Hibernate.initialize(this.internalAuditor);
      } catch (Exception ignored) {
      }
      if (!org.hibernate.Hibernate.isInitialized(this.internalAuditor)) {
        return null;
      }
    }
    return internalAuditor;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public InternalAuditor getInternalAuditor() {
    if (this.internalAuditor != null) {
      try {
        org.hibernate.Hibernate.initialize(this.internalAuditor);
      } catch (Exception ignored) {
      }
      if (!org.hibernate.Hibernate.isInitialized(this.internalAuditor)) {
        return null;
      }
    }
    return internalAuditor;
  }

  public void setEmployee(InternalAuditor internalAuditor) {
    this.internalAuditor = internalAuditor;
  }
}
