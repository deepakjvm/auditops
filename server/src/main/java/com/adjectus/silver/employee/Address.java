package com.adjectus.silver.employee;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.silver.city.City;

@Embeddable
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class Address {
  private String detailedAddress;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "city_id")
  private City city;

  @Transient
  @JsonProperty("cityName")
  public String getCityName() {
    return city != null ? city.getName() : null;
  }

  @Transient
  @JsonProperty("cityId")
  public Long getCityId() {
    return city != null ? city.getId() : null;
  }
}
