package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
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
@Table(name = "completed")
public class Completed {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate date;
  private String notes;
  private String signOffCopyUrl;
  private String varianceReportUrl;
  private String status = "DRAFT"; // "DRAFT", "IN_REVIEW", "APPROVED", or "REJECTED"
  private LocalDateTime submittedAt;
  private LocalDateTime approvedAt;
  private Long approvedById;
  private String approvedByEmail;
  private String approvedByName;
  private String rejectionReason;
  private LocalDateTime rejectedAt;
  private Long rejectedById;
  private String rejectedByEmail;
  private String rejectedByName;

  private Boolean varianceReportUploadedByAuditor = false;
  private Boolean signOffCopyUploadedByAuditor = false;
  private LocalDateTime varianceReportUploadedAt;
  private LocalDateTime signOffCopyUploadedAt;

  @jakarta.persistence.Column(name = "physical_stock_qty")
  private Integer physicalStockQty;

  @jakarta.persistence.Column(name = "physical_stock_value")
  private Double physicalStockValue;

  @jakarta.persistence.Column(name = "storage_purged", nullable = false)
  private Boolean storagePurged = false;

  @jakarta.persistence.Column(name = "purged_at")
  private LocalDateTime purgedAt;

  @jakarta.persistence.PrePersist
  public void prePersist() {
    if (this.status == null || this.status.isBlank()) {
      this.status = "DRAFT";
    }
  }

  public Completed(
      Long id,
      LocalDate date,
      String notes,
      String signOffCopyUrl,
      String varianceReportUrl) {
    this.id = id;
    this.date = date;
    this.notes = notes;
    this.signOffCopyUrl = signOffCopyUrl;
    this.varianceReportUrl = varianceReportUrl;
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
      this.varianceReportUploadedByAuditor = orig.getVarianceReportUploadedByAuditor();
      this.signOffCopyUploadedByAuditor = orig.getSignOffCopyUploadedByAuditor();
      this.varianceReportUploadedAt = orig.getVarianceReportUploadedAt();
      this.signOffCopyUploadedAt = orig.getSignOffCopyUploadedAt();
      this.physicalStockQty = orig.getPhysicalStockQty();
      this.physicalStockValue = orig.getPhysicalStockValue();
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
}
