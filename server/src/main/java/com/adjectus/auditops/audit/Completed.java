package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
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
@Table(name = "completed")
public class Completed {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate date;
  private String notes;
  private String signOffCopyUrl;
  private String varianceReportUrl;
  private String status = "APPROVED"; // "IN_REVIEW" or "APPROVED"
  private LocalDateTime submittedAt = LocalDateTime.now();
  private LocalDateTime approvedAt;
  private Long approvedById;
  private String approvedByEmail;
  private String approvedByName;
  private String rejectionReason;
  private LocalDateTime rejectedAt;
  private Long rejectedById;
  private String rejectedByEmail;
  private String rejectedByName;

  @jakarta.persistence.PrePersist
  public void prePersist() {
    if (this.status == null || this.status.isBlank()) {
      this.status = "APPROVED";
    }
    if (this.submittedAt == null) {
      this.submittedAt = LocalDateTime.now();
    }
  }

  @ManyToOne
  @JoinColumn(name = "internal_auditor_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private InternalAuditor internalAuditor;

  public Completed(
      Long id,
      LocalDate date,
      String notes,
      String signOffCopyUrl,
      String varianceReportUrl,
      InternalAuditor internalAuditor) {
    this.id = id;
    this.date = date;
    this.notes = notes;
    this.signOffCopyUrl = signOffCopyUrl;
    this.varianceReportUrl = varianceReportUrl;
    this.internalAuditor = internalAuditor;
    this.status = "APPROVED";
    this.submittedAt = LocalDateTime.now();
    this.approvedAt = LocalDateTime.now();
  }

  public Completed(Completed orig, String signOffCopyUrl, String varianceReportUrl) {
    if (orig != null) {
      this.id = orig.getId();
      this.date = orig.getDate();
      this.notes = orig.getNotes();
      this.signOffCopyUrl = signOffCopyUrl;
      this.varianceReportUrl = varianceReportUrl;
      this.status = orig.getStatus();
      this.submittedAt = orig.getSubmittedAt();
      this.approvedAt = orig.getApprovedAt();
      this.approvedById = orig.getApprovedById();
      this.approvedByEmail = orig.getApprovedByEmail();
      this.approvedByName = orig.getApprovedByName();
      this.rejectionReason = orig.getRejectionReason();
      this.rejectedAt = orig.getRejectedAt();
      this.rejectedById = orig.getRejectedById();
      this.rejectedByEmail = orig.getRejectedByEmail();
      this.rejectedByName = orig.getRejectedByName();
      this.internalAuditor = orig.getInternalAuditor();
    }
  }

  public String getApprovedBy() {
    return approvedByName != null ? approvedByName : approvedByEmail;
  }

  public void setApprovedBy(String approvedBy) {
    this.approvedByName = approvedBy;
  }

  public String getRejectedBy() {
    return rejectedByName != null ? rejectedByName : rejectedByEmail;
  }

  public void setRejectedBy(String rejectedBy) {
    this.rejectedByName = rejectedBy;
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
