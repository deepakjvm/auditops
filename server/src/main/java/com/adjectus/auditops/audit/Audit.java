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

  private LocalDate createdAt;

  private LocalDate auditDate;
  private LocalTime timeFrom;
  private LocalTime timeTo;
  private Integer stockQty;
  private Integer stockValue;
  private Integer physicalStockQty;
  private Double physicalStockValue;
  private String note;
  private LocalDateTime assignedAt;
  private String externalAccessToken;

  private String commercial;

  @PrePersist
  public void ensureDefaults() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = java.util.UUID.randomUUID().toString().replace("-", "");
    }
    if (this.createdAt == null) {
      this.createdAt = LocalDate.now();
    }
  }

  @ManyToOne
  @JoinColumn(name = "store_id")
  private Store store;

  @ManyToOne
  @JoinColumn(name = "proforma_id")
  private ProformaInvoice proforma;

  @OneToOne(cascade = CascadeType.ALL)
  @JoinColumn(name = "completed_id")
  private Completed completed;

  @OneToOne(cascade = CascadeType.ALL)
  @JoinColumn(name = "cancelled_id")
  private Cancelled cancelled;

  @OneToOne(mappedBy = "audit", fetch = jakarta.persistence.FetchType.LAZY)
  @JsonIgnoreProperties({"audit", "hibernateLazyInitializer", "handler"}) private BillingRequest billingRequest;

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
          + "(SELECT COUNT(*) FROM assigned_agents aa WHERE aa.audit_id = id))")
  private Integer assignedCount;

  @org.hibernate.annotations.Formula(
      "((SELECT COUNT(*) FROM assigned_employees ae WHERE ae.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_freelancers af WHERE af.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_agents aa WHERE aa.audit_id = id))")
  private Integer mandaysFormula;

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
        this.assignedAt != null
            || (this.assignedCount != null && this.assignedCount > 0);

    if (this.auditDate != null) {
      LocalDate today = LocalDate.now();
      LocalTime now = LocalTime.now();
      boolean isNightShift =
          (this.timeFrom != null && this.timeTo != null)
              ? this.timeTo.isBefore(this.timeFrom)
              : (this.store != null && this.store.getShift() == Shift.NIGHT_SHIFT);

      boolean isCurrentlyRunning = false;
      if (this.auditDate.isEqual(today)) {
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
      } else if (isNightShift && this.auditDate.isEqual(today.minusDays(1))) {
        if (this.timeTo != null) {
          isCurrentlyRunning = now.isBefore(this.timeTo);
        }
      }

      if (isAssigned) {
        if (isCurrentlyRunning) {
          return "running";
        }
        return "assigned";
      }

      if (isCurrentlyRunning) {
        return "unassigned";
      }

      if (this.auditDate.isBefore(today)) {
        if (isNightShift && this.auditDate.isEqual(today.minusDays(1))) {
          if (this.timeTo != null && !now.isBefore(this.timeTo)) {
            return "missed";
          }
        } else {
          return "missed";
        }
      } else if (this.auditDate.isEqual(today)) {
        if (this.timeTo != null) {
          if (!isNightShift && !now.isBefore(this.timeTo)) {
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

  public LocalDate getScheduledDate() {
    return this.auditDate;
  }

  public void setScheduledDate(LocalDate scheduledDate) {
    this.auditDate = scheduledDate;
  }
}
