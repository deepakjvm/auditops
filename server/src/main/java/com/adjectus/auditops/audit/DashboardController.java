package com.adjectus.auditops.audit;

import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.audit.dto.DashboardStatsResponse;
import com.adjectus.auditops.audit.dto.ScheduledFilters;
import com.adjectus.auditops.common.dto.DateRange;

@RestController
public class DashboardController {
  private final AuditService auditService;
  private final ScheduledService scheduledService;
  private final PendingService pendingService;
  private final CompletedService completedService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public DashboardController(
      AuditService auditService,
      ScheduledService scheduledService,
      PendingService pendingService,
      CompletedService completedService) {
    this.auditService = auditService;
    this.scheduledService = scheduledService;
    this.pendingService = pendingService;
    this.completedService = completedService;
  }

  @GetMapping({"/api/dashboard/stats", "/api/audits/dashboard/stats"})
  public ResponseEntity<DashboardStatsResponse> getDashboardStats(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) Boolean isOyo) {

    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    DateRange dateRange = parseDateRangeFilter(filter);

    long pendingCount = auditService.getPendingCompletionCount(targetPmId, dateRange, targetIsOyo);
    long unscheduledCount = pendingService.getPendingCount(targetPmId, targetIsOyo);

    long unassignedCount;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
        if (targetIsOyo == null && filters.isOyo() != null) {
          targetIsOyo = filters.isOyo();
        }
        if ((targetPmId != null && filters.pmId() == null) || (targetIsOyo != null && filters.isOyo() == null)) {
          filters =
              new ScheduledFilters(
                  filters.clientId(),
                  filters.q(),
                  filters.cityId(),
                  filters.scheduledDateRange(),
                  filters.brandId(),
                  filters.dateRange(),
                  filters.missed(),
                  targetPmId != null ? targetPmId : filters.pmId(),
                  targetIsOyo);
        }
        unassignedCount = scheduledService.getUnassignedCount(filters);
      } catch (Exception e) {
        unassignedCount = scheduledService.getScheduledCount(targetPmId, targetIsOyo);
      }
    } else {
      unassignedCount = scheduledService.getScheduledCount(targetPmId, targetIsOyo);
    }

    long todayCount = auditService.getTodayCount(targetPmId, targetIsOyo);
    long tomorrowCount = auditService.getTomorrowCount(targetPmId, targetIsOyo);

    long completedCount;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        CompletedFilters cFilters = mapper.readValue(filter, CompletedFilters.class);
        if (targetIsOyo == null && cFilters.isOyo() != null) {
          targetIsOyo = cFilters.isOyo();
        }
        if ((targetPmId != null && cFilters.pmId() == null) || (targetIsOyo != null && cFilters.isOyo() == null)) {
          cFilters =
              new CompletedFilters(
                  cFilters.clientId(),
                  cFilters.q(),
                  cFilters.cityId(),
                  cFilters.scheduledDateRange(),
                  cFilters.vendorId(),
                  cFilters.employeeId(),
                  cFilters.variableId(),
                  cFilters.brandId(),
                  cFilters.dateRange(),
                  cFilters.billingStatus(),
                  targetPmId != null ? targetPmId : cFilters.pmId(),
                  targetIsOyo);
        }
        completedCount = completedService.getAggregates(cFilters).auditsCount();
      } catch (Exception e) {
        completedCount = completedService.getCompletedCount(targetPmId, targetIsOyo);
      }
    } else {
      completedCount = completedService.getCompletedCount(targetPmId, targetIsOyo);
    }

    long rescheduledCount = scheduledService.getRescheduledAuditsCount(targetPmId, dateRange, targetIsOyo);
    long unassignedWithin2Days = scheduledService.getScheduledWithin2Days(targetPmId, targetIsOyo);
    long unscheduledFor7Days = pendingService.getPendingFor7Days(targetPmId, targetIsOyo);

    DashboardStatsResponse resp =
        new DashboardStatsResponse(
            pendingCount,
            unscheduledCount,
            unassignedCount,
            todayCount,
            tomorrowCount,
            completedCount,
            rescheduledCount,
            unassignedWithin2Days,
            unscheduledFor7Days);

    return ResponseEntity.ok(resp);
  }

  private Long parsePmIdFilter(String filter, Long pmId) {
    if (pmId != null) return pmId;
    if (filter == null || filter.isBlank() || filter.equals("{}")) return null;
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("pmId") && !node.get("pmId").isNull()) {
        return node.get("pmId").asLong();
      }
    } catch (Exception ignored) {}
    return null;
  }

  private Boolean parseIsOyoFilter(String filter, Boolean isOyo) {
    if (isOyo != null) return isOyo;
    if (filter == null || filter.isBlank() || filter.equals("{}")) return null;
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("isOyo") && !node.get("isOyo").isNull()) {
        return node.get("isOyo").asBoolean();
      }
    } catch (Exception ignored) {}
    return null;
  }

  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) return null;
    try {
      JsonNode node = mapper.readTree(filter);
      JsonNode rangeNode = null;
      if (node.has("dateRange") && !node.get("dateRange").isNull()) {
        rangeNode = node.get("dateRange");
      } else if (node.has("scheduledDateRange") && !node.get("scheduledDateRange").isNull()) {
        rangeNode = node.get("scheduledDateRange");
      }
      if (rangeNode != null && !rangeNode.isNull()) {
        LocalDate from =
            rangeNode.has("from") && !rangeNode.get("from").isNull() && !rangeNode.get("from").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("from").asText().trim())
                : null;
        LocalDate to =
            rangeNode.has("to") && !rangeNode.get("to").isNull() && !rangeNode.get("to").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("to").asText().trim())
                : null;
        if (from != null || to != null) {
          return new DateRange(from, to != null ? to : from);
        }
      }
    } catch (Exception ignored) {}
    return null;
  }
}
