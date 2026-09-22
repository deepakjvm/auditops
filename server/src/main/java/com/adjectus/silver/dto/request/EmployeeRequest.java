package com.adjectus.silver.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EmployeeRequest(
    String name,
    String phoneNum,
    String email,
    String designation,
    String vehicle,
    AddressRequest address) {

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record AddressRequest(
      String detailedAddress,
      Long cityId,
      String cityName,
      CityRef city) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CityRef(Long id, String name) {}

    public Long resolveCityId() {
      if (cityId != null) {
        return cityId;
      }
      if (city != null && city.id() != null) {
        return city.id();
      }
      return null;
    }

    public String resolveCityName() {
      if (cityName != null && !cityName.isBlank()) {
        return cityName;
      }
      if (city != null && city.name() != null && !city.name().isBlank()) {
        return city.name();
      }
      return null;
    }
  }

  public EmployeeRequest(String name, String phoneNum) {
    this(name, phoneNum, null, null, null, null);
  }

  public EmployeeRequest(
      String name,
      String phoneNum,
      String email,
      String designation,
      String vehicle) {
    this(name, phoneNum, email, designation, vehicle, null);
  }
}
