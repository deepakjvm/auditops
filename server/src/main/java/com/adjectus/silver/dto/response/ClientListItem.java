package com.adjectus.silver.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public record ClientListItem(
    Long id,
    String clientName,
    String clientRbm,
    String clientRbmNum,
    Long auditsCnt,
    LocalDateTime latestTimestamp) {

  public ClientListItem(
      Long id, String clientName, String clientRbm, String clientRbmNum, Long auditsCnt) {
    this(id, clientName, clientRbm, clientRbmNum, auditsCnt, null);
  }

  @JsonProperty("latestScheduledAt")
  public LocalDateTime getLatestScheduledAt() {
    return latestTimestamp;
  }

  @JsonProperty("latestAssignedAt")
  public LocalDateTime getLatestAssignedAt() {
    return latestTimestamp;
  }
}

