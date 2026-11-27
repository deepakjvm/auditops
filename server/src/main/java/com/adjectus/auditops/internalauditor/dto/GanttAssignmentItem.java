package com.adjectus.auditops.internalauditor.dto;

import java.time.LocalDate;

public record GanttAssignmentItem(
    Long auditId,
    LocalDate scheduledDate,
    Integer mandays,
    String timeFrom,
    String timeTo,
    String shift,
    String status,
    String partyCode,
    String partyName,
    String hotelName,
    String operator,
    String brandName,
    String clientName,
    String cityName,
    Boolean isOyo,
    Long pmId,
    String pmEmail,
    String pmName,
    Boolean canViewAudit
) {
  public GanttAssignmentItem(
      Long auditId,
      LocalDate scheduledDate,
      Integer mandays,
      String timeFrom,
      String timeTo,
      String shift,
      String status,
      String partyCode,
      String partyName,
      String hotelName,
      String operator,
      String brandName,
      String clientName,
      String cityName,
      Boolean isOyo) {
    this(
        auditId,
        scheduledDate,
        mandays,
        timeFrom,
        timeTo,
        shift,
        status,
        partyCode,
        partyName,
        hotelName,
        operator,
        brandName,
        clientName,
        cityName,
        isOyo,
        null,
        null,
        null,
        null);
  }
}
