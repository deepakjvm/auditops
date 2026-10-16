package com.adjectus.auditops.freelancer;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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

  @jakarta.persistence.Transient
  @JsonProperty("hasCompletedAudits")
  private Boolean hasCompletedAudits;

  @jakarta.persistence.Transient
  @JsonProperty("auditingThatDay")
  private Boolean auditingThatDay;

  public Freelancer(Long id, String name, String phoneNum, Integer fee, String location) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.fee = fee;
    this.location = location;
    this.role = "ROLE_AUDITOR";
  }
}
