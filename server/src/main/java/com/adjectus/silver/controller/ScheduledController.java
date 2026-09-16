package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.ScheduledFilters;
import com.adjectus.silver.dto.request.AssignAuditorsRequest;
import com.adjectus.silver.dto.response.AuditSummaryResponse;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.service.ScheduledService;
import com.adjectus.silver.util.RaQueryParser;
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

@RestController
public class ScheduledController {
  private final ScheduledService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ScheduledController(ScheduledService scheduledService) {
    this.svc = scheduledService;
  }

  @GetMapping("/api/audits/scheduled")
  public ResponseEntity<List<Audit>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/scheduled/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id", "a.store.brand.client.id",
            "clientName", "a.store.brand.client.name",
            "auditsCnt", "Count(*)",
            "totalAmount", "Sum(a.proforma.amount)",
            "latestScheduledAt", "Max(a.scheduledAt)");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ClientListItem> page = svc.getClientLi(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsWithScheduledAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    return parsedSort[1].equals("ASC")
        ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
        : Sort.by(fieldMap.get(parsedSort[0])).descending();
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }
  @GetMapping("/api/audits/scheduled/forClient")
  public ResponseEntity<List<Audit>> getForClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/scheduled/getAvailableEmployees")
  public ResponseEntity<List<Employee>> getFreeEmployees() {
    List<Employee> freeEmployees = svc.getFreeEmployees();

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "availableEmployees " + "1" + "-" + freeEmployees.size() + "/" + freeEmployees.size());

    return ResponseEntity.ok().headers(headers).body(freeEmployees);
  }

  @GetMapping("/api/audits/scheduled/getAvailableVariables")
  public ResponseEntity<List<Variable>> getFreeVariables(@RequestParam String filter) {
    Long vendorId =
        mapper.readValue(filter, new TypeReference<Map<String, Long>>() {}).get("vendorId");
    List<Variable> freeVariables = svc.getFreeVariables(vendorId);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "availableVariables " + "1" + "-" + freeVariables.size() + "/" + freeVariables.size());

    return ResponseEntity.ok().headers(headers).body(freeVariables);
  }

  @GetMapping("/api/audits/scheduled/{id}")
  public ResponseEntity<Audit> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map((audit) -> ResponseEntity.ok().body(audit))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/scheduled/{id}")
  public Audit assignAuditors(@PathVariable Long id, @RequestBody AssignAuditorsRequest reqBody) {
    return svc.assignAuditors(id, reqBody.employeeIds(), reqBody.vendorId(), reqBody.variableIds());
  }

  @GetMapping("/api/audits/scheduled/thisWeekCnt")
  public Long getWeekCount() {
    return svc.getWeekCount();
  }

  @GetMapping("/api/audits/scheduled/count")
  public Long getScheduledCount() {
    return svc.getScheduledCount();
  }

  @GetMapping({"/api/audits/scheduled/aggregates", "/api/audits/scheduled/summary"})
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    ScheduledFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, ScheduledFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @GetMapping("/api/audits/scheduled/within2Days")
  public Long getScheduledWithin2Days() {
    return svc.getScheduledWithin2Days();
  }
}
