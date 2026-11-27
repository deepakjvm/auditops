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
@Table(name = "audit_qc_media")
public class AuditQcMedia {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id", nullable = false)
  private Audit audit;

  @Column(name = "media_type", nullable = false)
  private String mediaType; // IMAGE or VIDEO

  @Column(name = "media_url")
  private String mediaUrl;

  @Column(name = "original_filename")
  private String originalFilename;

  @Column(name = "file_size_bytes")
  private Long fileSizeBytes;

  @Column(name = "duration_seconds")
  private Double durationSeconds;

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

  public AuditQcMedia(
      Audit audit,
      String mediaType,
      String mediaUrl,
      String originalFilename,
      Long fileSizeBytes,
      Double durationSeconds,
      String uploaderType,
      Long uploaderId,
      String uploaderName,
      String uploaderEmail) {
    this.audit = audit;
    this.mediaType = mediaType;
    this.mediaUrl = mediaUrl;
    this.originalFilename = originalFilename;
    this.fileSizeBytes = fileSizeBytes;
    this.durationSeconds = durationSeconds;
    this.uploaderType = uploaderType;
    this.uploaderId = uploaderId;
    this.uploaderName = uploaderName;
    this.uploaderEmail = uploaderEmail;
    this.createdAt = LocalDateTime.now();
  }
}
