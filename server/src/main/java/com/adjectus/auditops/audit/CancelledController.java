package com.adjectus.auditops.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.CancelledFilters;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class CancelledController {
  private final CancelledService svc;
  private final AuditService auditService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public CancelledController(CancelledService cancelledService, AuditService auditService) {
    this.svc = cancelledService;
    this.auditService = auditService;
  }

  @GetMapping("/api/audits/cancelled")
  public ResponseEntity<List<Audit>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    CancelledFilters filters = mapper.readValue(filter, CancelledFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end =
        page.getNumberOfElements() > 0
            ? (rangeValues[0] + page.getNumberOfElements() - 1)
            : rangeValues[0];
    headers.add(
        "Content-Range",
        "cancelledAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/cancelled/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id",
            "a.store.brand.client.id",
            "clientName",
            "a.store.brand.client.name",
            "auditsCnt",
            "Count(*)",
            "totalAmount",
            "Sum(a.proforma.amount))");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ClientListItem> page = svc.getClientLi(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsWithCancelledAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    return parsedSort[1].equals("ASC")
        ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
        : Sort.by(fieldMap.get(parsedSort[0])).descending();
  }

  @GetMapping({"/api/audits/cancelled/forClient", "/api/audits/cancelled/forClient/{clientId}"})
  public ResponseEntity<List<Audit>> getForClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    return getAll(range, sort, filter);
  }

  @GetMapping("/api/audits/cancelled/{id}")
  public ResponseEntity<AuditDetailResponse> getOne(@PathVariable long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping("/api/audits/cancelled/count")
  public Long getCancelledCount(@RequestParam(required = false) String filter) {
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        CancelledFilters filters = mapper.readValue(filter, CancelledFilters.class);
        return svc.getAggregates(filters).auditsCount();
      } catch (Exception ignored) {
      }
    }
    return svc.getCancelledCount();
  }

  @GetMapping({"/api/audits/cancelled/aggregates", "/api/audits/cancelled/summary"})
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    CancelledFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, CancelledFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @PutMapping({
    "/api/audits/cancelled/{id}/reset-to-pending",
    "/api/audits/cancelled/{id}/reset-pending",
    "/api/audits/cancelled/{id}/reset-to-unscheduled",
    "/api/audits/cancelled/{id}/reset-unscheduled"
  })
  public ResponseEntity<Audit> resetToPending(@PathVariable Long id) {
    return ResponseEntity.ok(auditService.resetToPending(id));
  }

  @PutMapping({
    "/api/audits/cancelled/bulk-reset-to-pending",
    "/api/audits/cancelled/reset-to-pending",
    "/api/audits/cancelled/bulk-reset-to-unscheduled",
    "/api/audits/cancelled/reset-to-unscheduled"
  })
  public ResponseEntity<List<Audit>> resetToPendingBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    return ResponseEntity.ok(auditService.resetToPendingBulk(auditIds));
  }
}
