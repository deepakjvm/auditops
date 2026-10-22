package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.Upcoming;
import com.adjectus.auditops.audit.dto.UpcomingFilters;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.security.SecurityUtils;

@RestController
public class AuditController {
  private final AuditService svc;
  private final ProjectMgrRepository projectMgrRepo;
  private final AuditorService auditorService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditController(
      AuditService auditService,
      ProjectMgrRepository projectMgrRepo,
      AuditorService auditorService) {
    this.svc = auditService;
    this.projectMgrRepo = projectMgrRepo;
    this.auditorService = auditorService;
  }

  private Long parsePmIdFilter(String filter, Long pmId) {
    if (pmId != null) {
      return pmId;
    }
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("pmId") && !node.get("pmId").isNull()) {
        return node.get("pmId").asLong();
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  private String resolveTargetPmEmail(String filter, Long pmId) {
    if (!SecurityUtils.isCurrentUserBusinessHead()) {
      return null;
    }
    Long targetPmId = parsePmIdFilter(filter, pmId);
    if (targetPmId != null) {
      return projectMgrRepo
          .findById(targetPmId)
          .map(com.adjectus.auditops.auth.ProjectManager::getEmail)
          .orElse(null);
    }
    return null;
  }

  @GetMapping({"/api/audits/upcoming", "/api/audits/next7Days"})
  public ResponseEntity<List<Upcoming>> getUpcomingAudits(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    UpcomingFilters upcomingFilters = parseUpcomingFilters(filter);
    List<Upcoming> audits = svc.getUpcomingAudits(sorting, upcomingFilters);
    int total = audits.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          audits = audits.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "upcomingAudits " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(audits);
  }

  @GetMapping("/api/audits/todayCount")
  public Long getTodayCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    return svc.getTodayCount(targetPmId);
  }

  @GetMapping("/api/audits/tomorrowCount")
  public Long getTomorrowCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    return svc.getTomorrowCount(targetPmId);
  }


  private UpcomingFilters parseUpcomingFilters(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      DateRange dateRange = parseDateRangeFilter(filter);
      Long clientId =
          node.has("clientId") && !node.get("clientId").isNull()
              ? node.get("clientId").asLong()
              : null;
      Long cityId =
          node.has("cityId") && !node.get("cityId").isNull() ? node.get("cityId").asLong() : null;
      Long vendorId =
          node.has("vendorId") && !node.get("vendorId").isNull()
              ? node.get("vendorId").asLong()
              : null;
      Long employeeId =
          node.has("employeeId") && !node.get("employeeId").isNull()
              ? node.get("employeeId").asLong()
              : null;
      String q =
          node.has("q") && !node.get("q").isNull() && !node.get("q").asText().isBlank()
              ? node.get("q").asText().trim()
              : null;
      String status =
          node.has("status") && !node.get("status").isNull() && !node.get("status").asText().isBlank()
              ? node.get("status").asText().trim()
              : null;
      Long pmId =
          node.has("pmId") && !node.get("pmId").isNull()
              ? node.get("pmId").asLong()
              : null;

      return new UpcomingFilters(
          clientId, q, cityId, vendorId, employeeId, status, dateRange, dateRange, pmId);
    } catch (Exception ignored) {
    }
    return null;
  }

  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      JsonNode rangeNode = null;
      if (node.has("dateRange") && !node.get("dateRange").isNull()) {
        rangeNode = node.get("dateRange");
      } else if (node.has("scheduledDateRange") && !node.get("scheduledDateRange").isNull()) {
        rangeNode = node.get("scheduledDateRange");
      } else if (node.has("createdDateRange") && !node.get("createdDateRange").isNull()) {
        rangeNode = node.get("createdDateRange");
      }
      if (rangeNode != null && !rangeNode.isNull()) {
        LocalDate from =
            rangeNode.has("from")
                    && !rangeNode.get("from").isNull()
                    && !rangeNode.get("from").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("from").asText().trim())
                : null;
        LocalDate to =
            rangeNode.has("to")
                    && !rangeNode.get("to").isNull()
                    && !rangeNode.get("to").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("to").asText().trim())
                : null;
        if (from != null || to != null) {
          return new DateRange(from, to != null ? to : from);
        }
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @GetMapping("/api/audits/byCity")
  public ResponseEntity<List<CityCount>> getAuditsByCity(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);
    List<CityCount> list = svc.getAuditsByCity(sorting, dateRange, targetPmEmail);
    int total = list.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          list = list.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByCity " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(list);
  }

  @GetMapping("/api/audits/byClient")
  public ResponseEntity<List<ClientCount>> getAuditsByClient(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);
    List<ClientCount> clients = svc.getAuditsByClient(sorting, dateRange, targetPmEmail);
    int total = clients.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          clients = clients.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByClient " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(clients);
  }

  @GetMapping("/api/audits/{id}")
  public ResponseEntity<AuditDetailResponse> getAuditDetails(@PathVariable Long id) {
    return svc.getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/{id}/cancel")
  public ResponseEntity<Audit> cancelAudit(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> reqBody) {
    String reason =
        (reqBody != null && reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    Audit cancelled = svc.cancelAudit(id, reason);
    return ResponseEntity.ok(cancelled);
  }

  @PutMapping({"/api/audits/bulk-cancel", "/api/audits/cancel"})
  public ResponseEntity<List<Audit>> cancelAuditsBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new java.util.ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    String reason =
        (reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    return ResponseEntity.ok(svc.cancelAuditsBulk(auditIds, reason));
  }

  @PutMapping({"/api/audits/{id}/reset-to-pending", "/api/audits/{id}/reset-pending"})
  public ResponseEntity<Audit> resetToPending(@PathVariable Long id) {
    return ResponseEntity.ok(svc.resetToPending(id));
  }

  @PutMapping({"/api/audits/bulk-reset-to-pending", "/api/audits/bulk-reset-pending"})
  public ResponseEntity<List<Audit>> resetToPendingBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new java.util.ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    return ResponseEntity.ok(svc.resetToPendingBulk(auditIds));
  }

  @GetMapping(value = {"/api/audits/{id}/selfies/{selfieId}/file", "/api/audits/{id}/selfies/{selfieId}/image"})
  public ResponseEntity<byte[]> getSelfieFile(
      @PathVariable Long id,
      @PathVariable Long selfieId) {
    byte[] data = auditorService.getSelfieFile(id, selfieId);
    String contentType = auditorService.determineContentType(selfieId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
        .body(data);
  }

  @GetMapping(value = {"/api/audits/{id}/qc-media/{mediaId}/file", "/api/audits/{id}/qc-media/{mediaId}/stream"})
  public ResponseEntity<byte[]> getQcMediaFile(
      @PathVariable Long id,
      @PathVariable Long mediaId) {
    byte[] data = auditorService.getQcMediaFile(id, mediaId);
    String contentType = auditorService.determineQcMediaContentType(mediaId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
        .body(data);
  }
}
