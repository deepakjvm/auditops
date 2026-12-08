package com.adjectus.auditops.client.dto;

public interface ClientCount {
  Long getId();

  String getClient();

  Long getPending();

  Long getCompleted();

  Long getTotal();
}
