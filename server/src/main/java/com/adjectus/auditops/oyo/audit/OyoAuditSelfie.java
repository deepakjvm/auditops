package com.adjectus.auditops.oyo.audit;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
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
@Table(name = "oyo_audit_selfies")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class OyoAuditSelfie {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id", nullable = false)
  private OyoAudit audit;

  @Column(name = "type", nullable = false)
  private String type; // CHECKIN or CHECKOUT

  @Column(name = "selfie_url")
  private String selfieUrl;

  @Column(name = "uploader_id", nullable = false)
  private Long uploaderId;

  @Column(name = "uploader_name")
  private String uploaderName;

  @Column(name = "uploader_email")
  private String uploaderEmail;

  @Column(name = "storage_purged", nullable = false)
  private Boolean storagePurged = false;

  @Column(name = "purged_at")
  private LocalDateTime purgedAt;

  @Column(name = "captured_at")
  private LocalDateTime capturedAt;

  private Double latitude;
  private Double longitude;

  @PrePersist
  public void prePersist() {
    if (this.capturedAt == null) {
      this.capturedAt = LocalDateTime.now();
    }
  }
}
