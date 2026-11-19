package com.adjectus.auditops.oyo.audit;

import com.adjectus.auditops.oyo.hotel.Hotel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "oyo_audits")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class OyoAudit {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "hotel_id")
  private Hotel hotel;

  @Column(name = "completed_date")
  private LocalDate completedDate;

  @Column(name = "status", nullable = false)
  private String status = "DRAFT"; // DRAFT, IN_REVIEW, APPROVED, REJECTED

  @Column(name = "submitted_at")
  private LocalDateTime submittedAt;

  @Column(name = "approved_at")
  private LocalDateTime approvedAt;

  @Column(name = "approved_by_id")
  private Long approvedById;

  @Column(name = "approved_by_name")
  private String approvedByName;

  @Column(name = "approved_by_email")
  private String approvedByEmail;

  @Column(name = "rejected_at")
  private LocalDateTime rejectedAt;

  @Column(name = "rejected_by_id")
  private Long rejectedById;

  @Column(name = "rejected_by_name")
  private String rejectedByName;

  @Column(name = "rejected_by_email")
  private String rejectedByEmail;

  @Column(name = "rejection_reason", columnDefinition = "TEXT")
  private String rejectionReason;

  @Column(columnDefinition = "TEXT")
  private String notes;

  @Column(name = "created_at")
  private LocalDate createdAt;

  @Column(name = "assigned_at")
  private LocalDateTime assignedAt;

  @Column(name = "external_access_token")
  private String externalAccessToken;

  @OneToMany(
      mappedBy = "audit",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  private List<AssignedOyoAuditor> assignedAuditors = new ArrayList<>();

  public String getExternalAccessToken() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    }
    return this.externalAccessToken;
  }

  public String regenerateExternalAccessToken() {
    this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    return this.externalAccessToken;
  }

  @PrePersist
  public void prePersist() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    }
    if (this.createdAt == null) {
      this.createdAt = LocalDate.now();
    }
    if (this.status == null || this.status.isBlank()) {
      this.status = "DRAFT";
    }
  }
}
