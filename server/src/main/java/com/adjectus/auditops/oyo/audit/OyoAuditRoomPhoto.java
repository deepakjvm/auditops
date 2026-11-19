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
@Table(name = "oyo_audit_room_photos")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class OyoAuditRoomPhoto {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id", nullable = false)
  private OyoAudit audit;

  @Column(name = "photo_url", nullable = false)
  private String photoUrl;

  @Column(name = "original_filename")
  private String originalFilename;

  @Column(name = "file_size_bytes")
  private Long fileSizeBytes;

  @Column(name = "uploader_id")
  private Long uploaderId;

  @Column(name = "uploader_name")
  private String uploaderName;

  @Column(name = "uploaded_at")
  private LocalDateTime uploadedAt;

  @PrePersist
  public void prePersist() {
    if (this.uploadedAt == null) {
      this.uploadedAt = LocalDateTime.now();
    }
  }
}
