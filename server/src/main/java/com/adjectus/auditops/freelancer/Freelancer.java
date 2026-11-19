package com.adjectus.auditops.freelancer;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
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
@Table(name = "freelancers")
public class Freelancer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;
  private String email;
  private String password;
  private String role;
  private String avatar;
  private String location;
  private Integer fee;

  @jakarta.persistence.Column(name = "active", nullable = false)
  private Boolean active = true;

  @jakarta.persistence.Column(name = "is_oyo", nullable = false)
  private Boolean isOyo = false;

  private LocalDateTime createdAt = LocalDateTime.now();
  private String createdByName;
  private String createdByEmail;

  @Transient
  @JsonProperty("hasCompletedAudits")
  private Boolean hasCompletedAudits;

  @Transient
  @JsonProperty("hasOngoingAudits")
  private Boolean hasOngoingAudits = false;

  @Transient
  @JsonProperty("auditingThatDay")
  private Boolean auditingThatDay;

  @PrePersist
  public void prePersist() {
    if (this.createdAt == null) {
      this.createdAt = LocalDateTime.now();
    }
  }

  public Freelancer(Long id, String name, String phoneNum, Integer fee, String location) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.fee = fee;
    this.location = location;
    this.role = "ROLE_AUDITOR";
    this.createdAt = LocalDateTime.now();
  }
}
