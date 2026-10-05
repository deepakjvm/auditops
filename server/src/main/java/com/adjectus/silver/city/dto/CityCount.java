package com.adjectus.silver.city.dto;

public interface CityCount {
  Long getId();

  String getCity();

  Long getPending();

  Long getScheduled();

  Long getAssigned();

  Long getCompleted();

  Long getTotal();
}
