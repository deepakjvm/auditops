package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
@Table(name = "audit_post_completion_changes")
public class AuditPostCompletionChange {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "audit_id", nullable = false)
  @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
  @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "assignedEmployees", "assignedVendors", "assignedVars", "assignedFreelancers"})
  private Audit audit;

  @Column(name = "updated_by_name")
  private String updatedByName;

  @Column(name = "updated_by_email")
  private String updatedByEmail;

  @Column(name = "update_note", nullable = false, columnDefinition = "TEXT")
  private String updateNote;

  @Column(name = "changed_at", nullable = false)
  private LocalDateTime changedAt = LocalDateTime.now();

  @Column(name = "old_values_json", nullable = false, columnDefinition = "TEXT")
  private String oldValuesJson;

  @Column(name = "new_values_json", nullable = false, columnDefinition = "TEXT")
  private String newValuesJson;

  @Column(name = "changed_fields_summary", columnDefinition = "TEXT")
  private String changedFieldsSummary;

  @PrePersist
  public void prePersist() {
    if (this.changedAt == null) {
      this.changedAt = LocalDateTime.now();
    }
  }
}
