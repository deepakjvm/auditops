package com.adjectus.auditops.billing;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.vendor.Variable;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "billing_requests")
public class BillingRequest {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "audit_id", nullable = false)
  @JsonIgnoreProperties({"billingRequest", "hibernateLazyInitializer", "handler"})
  private Audit audit;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "internal_auditor_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private InternalAuditor internalAuditor;

  public InternalAuditor getEmployee() {
    return internalAuditor;
  }

  public void setEmployee(InternalAuditor internalAuditor) {
    this.internalAuditor = internalAuditor;
  }

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "freelancer_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private com.adjectus.auditops.freelancer.Freelancer freelancer;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "variable_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private Variable variable;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_manager_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private ProjectManager projectManager;

  private String status;
  private Integer totalAmount;
  private Integer travelAmount;
  private Integer foodAmount;
  private Integer accommodationAmount;
  private Integer otherAmount;
  private String notes;
  private String rejectionReason;
  private String disputeStatus;
  private LocalDateTime submittedAt;
  private LocalDateTime approvedAt;
  private LocalDateTime disputedAt;
  private LocalDateTime lastInteractionAt;
  private LocalDateTime createdAt;

  @OneToMany(mappedBy = "billingRequest", cascade = CascadeType.ALL, orphanRemoval = true)
  @JsonIgnoreProperties("billingRequest")
  private List<BillingItem> items = new ArrayList<>();

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "billing_request_audits",
      joinColumns = @JoinColumn(name = "billing_request_id"),
      inverseJoinColumns = @JoinColumn(name = "audit_id"))
  @JsonIgnoreProperties({"billingRequest", "hibernateLazyInitializer", "handler"})
  private List<Audit> audits = new ArrayList<>();

  @OneToMany(mappedBy = "billingRequest", cascade = CascadeType.ALL, orphanRemoval = true)
  @JsonIgnoreProperties("billingRequest")
  private List<BillingRequestApproval> approvals = new ArrayList<>();

  public void addAudit(Audit a) {
    if (a == null) return;
    if (audits.stream().noneMatch(existing -> existing.getId() != null && existing.getId().equals(a.getId()))) {
      audits.add(a);
    }
  }

  public void addApproval(BillingRequestApproval approval) {
    approvals.add(approval);
    approval.setBillingRequest(this);
  }

  public void addItem(BillingItem item) {
    items.add(item);
    item.setBillingRequest(this);
  }

  public void removeItem(BillingItem item) {
    items.remove(item);
    item.setBillingRequest(null);
  }
}
