package com.adjectus.auditops.city.dto;

public interface CityCount {
  Long getId();

  String getCity();

  Long getPending();

  Long getCompleted();

  Long getTotal();
}
