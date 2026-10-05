package com.adjectus.silver.client.dto;

public interface ClientCount {
  Long getId();

  String getClient();

  Long getPending();

  Long getScheduled();

  Long getAssigned();

  Long getCompleted();

  Long getTotal();
}
