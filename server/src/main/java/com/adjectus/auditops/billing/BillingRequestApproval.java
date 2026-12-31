package com.adjectus.auditops.billing;

import com.adjectus.auditops.auth.ProjectManager;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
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
@Table(name = "billing_request_approvals")
public class BillingRequestApproval {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "billing_request_id", nullable = false)
  @JsonIgnoreProperties({"approvals", "items", "audits", "hibernateLazyInitializer", "handler"})
  private BillingRequest billingRequest;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_manager_id", nullable = false)
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private ProjectManager projectManager;

  @Column(nullable = false)
  private String status = "PENDING";

  private LocalDateTime approvedAt;
  private String remarks;
}
