package com.adjectus.auditops.audit;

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
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class AuditController {
  private final AuditService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditController(AuditService auditService) {
    this.svc = auditService;
  }

  @GetMapping({"/api/audits/next7Days", "/api/audits/upcoming"})
  public ResponseEntity<List<Upcoming>> getAuditsForNext7Days(
      @RequestParam(required = false) String range, @RequestParam(required = false) String sort)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    List<Upcoming> audits = svc.getAuditsForNext7Days(sorting);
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
    headers.add("Content-Range", "next7DaysAudits " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(audits);
  }

  @GetMapping("/api/audits/todayCount")
  public Long getTodayCount() {
    return svc.getTodayCount();
  }

  @GetMapping("/api/audits/tomorrowCount")
  public Long getTomorrowCount() {
    return svc.getTomorrowCount();
  }


  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("dateRange")) {
        return mapper.treeToValue(node.get("dateRange"), DateRange.class);
      }
      if (node.has("scheduledDateRange")) {
        return mapper.treeToValue(node.get("scheduledDateRange"), DateRange.class);
      }
      if (node.has("createdDateRange")) {
        return mapper.treeToValue(node.get("createdDateRange"), DateRange.class);
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @GetMapping("/api/audits/byCity")
  public ResponseEntity<List<CityCount>> getAuditsByCity(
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
    DateRange dateRange = parseDateRangeFilter(filter);
    List<CityCount> list = svc.getAuditsByCity(sorting, dateRange);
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
      @RequestParam(required = false) String filter)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    List<ClientCount> clients = svc.getAuditsByClient(sorting, dateRange);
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
}
