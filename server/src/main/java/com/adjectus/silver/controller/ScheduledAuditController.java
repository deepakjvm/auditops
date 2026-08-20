package com.adjectus.silver.controller;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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

import com.adjectus.silver.dto.ScheduledClientLi;
import com.adjectus.silver.dto.AssignAuditorsRequest;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.EmployeeRepository;
import com.adjectus.silver.repository.VendorRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.service.ScheduledService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@RestController
public class ScheduledAuditController {
  private final ScheduledService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ScheduledAuditController(ScheduledService scheduledService) {
    this.svc = scheduledService;
  }

  @GetMapping("/api/audits/scheduled")
  public ResponseEntity<List<Audit>> getAll(@RequestParam String range, @RequestParam String sort,
      @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    OverviewFilters filters = mapper.readValue(filter, OverviewFilters.class);
    Page<Audit> page = svc.getAll(filters.cityId(), filters.clientId(), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/scheduled/filteredByClient")
  public ResponseEntity<List<ScheduledClientLi>> getAllFilteredByClient(@RequestParam String range,
      @RequestParam String sort,
      @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<ScheduledClientLi> page = svc.getScheduledClientsLi(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/scheduled/forClient")
  public ResponseEntity<List<Audit>> getForClient(@RequestParam String range,
      @RequestParam String sort, @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    ScheduledClientFilters filters = mapper.readValue(filter, ScheduledClientFilters.class);
    Page<Audit> page = svc.findScheduledByClientId(filters.clientId(), filters.q(), filters.cityId(), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/scheduled/getAvailableEmployees")
  public ResponseEntity<List<Employee>> getFreeEmployees() {
    List<Employee> freeEmployees = svc.getFreeEmployees();

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "availableEmployees " + "1" + "-" +
            freeEmployees.size() +
            "/" + freeEmployees.size());

    return ResponseEntity.ok().headers(headers).body(freeEmployees);
  }

  @GetMapping("/api/audits/scheduled/getAvailableVariables")
  public ResponseEntity<List<Variable>> getFreeVariables(@RequestParam String filter) {
    Long vendorId = mapper.readValue(filter, new TypeReference<Map<String, Long>>() {
    }).get("vendorId");
    List<Variable> freeVariables = svc.getFreeVariables(vendorId);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "availableVariables " + "1" + "-" +
            freeVariables.size() +
            "/" + freeVariables.size());

    return ResponseEntity.ok().headers(headers).body(freeVariables);
  }

  @GetMapping("/api/audits/scheduled/{id}")
  public ResponseEntity<Audit> getOne(@PathVariable long id) {
    return svc.getOne(id).map((audit) -> ResponseEntity.ok().body(audit))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/scheduled/{id}")
  public Audit assignAuditors(@PathVariable Long id, @RequestBody AssignAuditorsRequest reqBody) {
    return svc.assignAuditors(id, reqBody.employeeIds(), reqBody.vendorId(), reqBody.variableIds());
  }
}

record OverviewFilters(Long clientId, Long cityId) {

}

record ScheduledClientFilters(Long clientId, Long cityId, String q) {
}
