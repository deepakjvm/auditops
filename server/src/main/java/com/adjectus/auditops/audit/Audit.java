package com.adjectus.auditops.audit;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "audits")
public class Audit {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Integer stockQty;
  private Integer stockValue;
  private LocalDate scheduledDate;
  private LocalTime timeFrom;
  private LocalTime timeTo;
  private LocalDateTime scheduledAt;
  private LocalDateTime assignedAt;

  @Column(name = "commercial")
  private String commercial;

  @Column(name = "note", columnDefinition = "TEXT")
  private String note;

  @Column(name = "created_at")
  private LocalDate createdAt;

  @Column(name = "external_access_token")
  private String externalAccessToken;

  public String getExternalAccessToken() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = java.util.UUID.randomUUID().toString().replace("-", "");
    }
    return this.externalAccessToken;
  }

  public void setExternalAccessToken(String externalAccessToken) {
    this.externalAccessToken = externalAccessToken;
  }

  public String regenerateExternalAccessToken() {
    this.externalAccessToken = java.util.UUID.randomUUID().toString().replace("-", "");
    return this.externalAccessToken;
  }

  @PrePersist
  public void ensureDefaults() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = java.util.UUID.randomUUID().toString().replace("-", "");
    }
    if (this.createdAt == null) {
      this.createdAt = LocalDate.now();
    }
  }

  @OneToOne
  @JoinColumn(name = "store_id")
  private Store store;

  @ManyToOne
  @JoinColumn(name = "vendor_id")
  private Vendor vendor;

  @ManyToOne
  @JoinColumn(name = "proforma_id")
  private ProformaInvoice proforma;

  @OneToOne
  @JoinColumn(name = "completed_id")
  private Completed completed;

  @OneToOne
  @JoinColumn(name = "cancelled_id")
  private Cancelled cancelled;

  @OneToOne(mappedBy = "audit", fetch = jakarta.persistence.FetchType.LAZY)
  @JsonIgnoreProperties({"audit", "hibernateLazyInitializer", "handler"})
  private BillingRequest billingRequest;

  @OneToMany(
      mappedBy = "audit",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  @com.fasterxml.jackson.annotation.JsonIgnore
  private List<AuditRescheduling> reschedulings = new ArrayList<>();

  @org.hibernate.annotations.Formula("(SELECT COUNT(*) FROM audit_reschedulings ar WHERE ar.audit_id = id)")
  private Integer rescheduledCount;

  @org.hibernate.annotations.Formula(
      "((SELECT COUNT(*) FROM assigned_employees ae WHERE ae.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_freelancers af WHERE af.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_variables av WHERE av.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_vendors avend WHERE avend.audit_id = id))")
  private Integer assignedCount;

  @org.hibernate.annotations.Formula(
      "((SELECT COUNT(*) FROM assigned_employees ae WHERE ae.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_freelancers af WHERE af.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_variables av WHERE av.audit_id = id))")
  private Integer mandaysFormula;

  @jakarta.persistence.Transient
  private boolean assignmentsLoaded = false;

  @jakarta.persistence.Transient
  private List<AssignedEmployee> assignedEmps = new ArrayList<>();

  @jakarta.persistence.Transient
  private List<AssignedVariable> assignedVars = new ArrayList<>();

  @jakarta.persistence.Transient
  private List<AssignedFreelancer> assignedFreelancers = new ArrayList<>();

  @jakarta.persistence.Transient
  private List<AssignedVendor> assignedVendors = new ArrayList<>();

  public void setAssignedEmps(List<AssignedEmployee> assignedEmps) {
    this.assignedEmps = assignedEmps;
    this.assignmentsLoaded = true;
  }

  public void setAssignedVars(List<AssignedVariable> assignedVars) {
    this.assignedVars = assignedVars;
    this.assignmentsLoaded = true;
  }

  public void setAssignedFreelancers(List<AssignedFreelancer> assignedFreelancers) {
    this.assignedFreelancers = assignedFreelancers;
    this.assignmentsLoaded = true;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("internalEmployees")
  public List<String> getInternalEmployees() {
    List<String> names = new ArrayList<>();
    if (assignedEmps != null) {
      for (AssignedEmployee ae : assignedEmps) {
        if (ae.getEmployee() != null && ae.getEmployee().getName() != null) {
          names.add(ae.getEmployee().getName());
        }
      }
    }
    return names;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("projectManagerName")
  public String getProjectManagerName() {
    if (proforma != null && proforma.getProjectManager() != null) {
      String name = proforma.getProjectManager().getName();
      if (name != null && !name.isBlank()) {
        return name;
      }
      return proforma.getProjectManager().getEmail();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("mandays")
  public Integer getMandays() {
    if (assignmentsLoaded) {
      int count = 0;
      if (assignedEmps != null) {
        count += assignedEmps.size();
      }
      if (assignedVars != null) {
        count += assignedVars.size();
      }
      if (assignedFreelancers != null) {
        count += assignedFreelancers.size();
      }
      return count;
    }
    return mandaysFormula != null ? mandaysFormula : 0;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("isRescheduled")
  public boolean isRescheduled() {
    return rescheduledCount != null && rescheduledCount > 0;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("status")
  public String getStatus() {
    if (this.cancelled != null) {
      return "cancelled";
    }
    if (this.completed != null) {
      if ("APPROVED".equalsIgnoreCase(this.completed.getStatus())
          && this.completed.getApprovedAt() != null) {
        return "completed";
      }
      if ("IN_REVIEW".equalsIgnoreCase(this.completed.getStatus())
          || "REJECTED".equalsIgnoreCase(this.completed.getStatus())) {
        return "in_review";
      }
    }

    boolean isAssigned =
        this.vendor != null
            || this.assignedAt != null
            || (this.assignedCount != null && this.assignedCount > 0);

    if (this.scheduledDate != null) {
      LocalDate today = LocalDate.now();
      LocalTime now = LocalTime.now();
      boolean isNightShift =
          (this.timeFrom != null && this.timeTo != null)
              ? this.timeTo.isBefore(this.timeFrom)
              : (this.store != null && this.store.getShift() == Shift.NIGHT_SHIFT);

      boolean isCurrentlyRunning = false;
      if (this.scheduledDate.isEqual(today)) {
        if (this.timeFrom != null && this.timeTo != null) {
          isCurrentlyRunning =
              isNightShift
                  ? !now.isBefore(this.timeFrom)
                  : (!now.isBefore(this.timeFrom) && now.isBefore(this.timeTo));
        } else if (this.timeTo != null) {
          isCurrentlyRunning = now.isBefore(this.timeTo);
        } else if (this.timeFrom != null) {
          isCurrentlyRunning = !now.isBefore(this.timeFrom);
        } else {
          isCurrentlyRunning = true;
        }
      } else if (isNightShift && this.scheduledDate.isEqual(today.minusDays(1))) {
        if (this.timeTo != null) {
          isCurrentlyRunning = now.isBefore(this.timeTo);
        }
      }

      if (isCurrentlyRunning) {
        return "running";
      }

      if (isAssigned) {
        return "assigned";
      }

      if (this.scheduledDate.isBefore(today)) {
        if (isNightShift && this.scheduledDate.isEqual(today.minusDays(1))) {
          if (this.timeTo != null && !now.isBefore(this.timeTo)) {
            return "missed";
          }
        } else {
          return "missed";
        }
      } else if (this.scheduledDate.isEqual(today)) {
        if (this.timeTo != null) {
          if (!isNightShift && !now.isBefore(this.timeTo)) {
            return "missed";
          }
        } else if (this.timeFrom != null) {
          if (!now.isBefore(this.timeFrom)) {
            return "missed";
          }
        }
      }
      return "unassigned";
    }

    if (isAssigned) {
      return "assigned";
    }
    return "unscheduled";
  }
}
