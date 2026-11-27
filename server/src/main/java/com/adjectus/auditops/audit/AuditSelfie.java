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

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "audit_selfies")
public class AuditSelfie {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id", nullable = false)
  private Audit audit;

  @Column(name = "type", nullable = false)
  private String type; // CHECKIN or CHECKOUT

  @Column(name = "selfie_url")
  private String selfieUrl;

  @Column(name = "uploader_type", nullable = false)
  private String uploaderType; // EMPLOYEE or VARIABLE

  @Column(name = "uploader_id", nullable = false)
  private Long uploaderId;

  @Column(name = "uploader_name")
  private String uploaderName;

  @Column(name = "uploader_email", nullable = false)
  private String uploaderEmail;

  @Column(name = "storage_purged", nullable = false)
  private Boolean storagePurged = false;

  @Column(name = "purged_at")
  private LocalDateTime purgedAt;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt = LocalDateTime.now();

  public AuditSelfie(
      Audit audit,
      String type,
      String selfieUrl,
      String uploaderType,
      Long uploaderId,
      String uploaderName,
      String uploaderEmail) {
    this.audit = audit;
    this.type = type;
    this.selfieUrl = selfieUrl;
    this.uploaderType = uploaderType;
    this.uploaderId = uploaderId;
    this.uploaderName = uploaderName;
    this.uploaderEmail = uploaderEmail;
    this.createdAt = LocalDateTime.now();
  }
}
