package com.adjectus.auditops.oyo.audit;

import com.adjectus.auditops.oyo.internalauditor.OyoInternalAuditor;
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
@Table(name = "assigned_oyo_auditors")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class AssignedOyoAuditor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id", nullable = false)
  private OyoAudit audit;

  @ManyToOne
  @JoinColumn(name = "auditor_id", nullable = false)
  private OyoInternalAuditor auditor;

  @Column(name = "assigned_at")
  private LocalDateTime assignedAt;

  @PrePersist
  public void prePersist() {
    if (this.assignedAt == null) {
      this.assignedAt = LocalDateTime.now();
    }
  }
}
