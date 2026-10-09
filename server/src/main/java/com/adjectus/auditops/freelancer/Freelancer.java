package com.adjectus.auditops.freelancer;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.city.City;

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

  @ManyToOne
  @JoinColumn(name = "city_id")
  private City city;

  @jakarta.persistence.Transient
  @JsonProperty("cityId")
  public Long getCityId() {
    return city != null ? city.getId() : null;
  }
}
