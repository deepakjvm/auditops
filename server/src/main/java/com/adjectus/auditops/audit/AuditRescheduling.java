package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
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
@Table(name = "audit_reschedulings")
public class AuditRescheduling {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "audit_id", nullable = false)
  @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
  @JsonIgnoreProperties({"reschedulings", "hibernateLazyInitializer", "handler"})
  private Audit audit;

  @Column(name = "previous_date")
  private LocalDate previousDate;

  @Column(name = "new_date", nullable = false)
  private LocalDate newDate;

  @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
  private String reason;

  @Column(name = "rescheduled_by_name")
  private String rescheduledByName;

  @Column(name = "rescheduled_by_email")
  private String rescheduledByEmail;

  @Column(name = "rescheduled_at", nullable = false)
  private LocalDateTime rescheduledAt = LocalDateTime.now();

  @PrePersist
  public void prePersist() {
    if (this.rescheduledAt == null) {
      this.rescheduledAt = LocalDateTime.now();
    }
  }

  @JsonProperty("auditId")
  public Long getAuditId() {
    return audit != null ? audit.getId() : null;
  }
}
