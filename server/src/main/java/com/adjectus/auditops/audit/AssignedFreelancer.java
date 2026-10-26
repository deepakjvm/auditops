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
import com.adjectus.auditops.freelancer.Freelancer;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "assigned_freelancers")
public class AssignedFreelancer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id")
  private Audit audit;

  @ManyToOne
  @JoinColumn(name = "freelancer_id")
  private Freelancer freelancer;

  @Column(name = "reached_selfie_url")
  private String reachedSelfieUrl;

  @Column(name = "reached_at")
  private LocalDateTime reachedAt;

  @Column(name = "leaving_selfie_url")
  private String leavingSelfieUrl;

  @Column(name = "leaving_at")
  private LocalDateTime leavingAt;

  @Column(name = "fee")
  private Integer fee;

  public AssignedFreelancer(Long id, Audit audit, Freelancer freelancer) {
    this(id, audit, freelancer, null, null, null, null, null);
  }
}
