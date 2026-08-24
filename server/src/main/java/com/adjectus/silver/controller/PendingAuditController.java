package com.adjectus.silver.controller;

import java.time.LocalDate;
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

import com.adjectus.silver.service.PendingAuditService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.dto.PendingClientLi;

@RestController
public class PendingAuditController {
  private final PendingAuditService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public PendingAuditController(PendingAuditService pendingAuditService) {
    this.svc = pendingAuditService;
  }

  @GetMapping("/api/audits/pending")
  public ResponseEntity<List<PendingClientLi>> getClients(@RequestParam String range,
      @RequestParam String sort, @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<PendingClientLi> page = svc.getPendingClientsLi(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "pendingAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  // @PostMapping("/api/audits/pending/import")
  // public List<Audit> importExcel(@RequestParam("excel") MultipartFile excel)
  // throws IOException {
  // return svc.createFromExcel(excel);
  // }

  @GetMapping("/api/audits/pending/forClient")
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

    PendingAuditsFilters filters = mapper.readValue(filter, PendingAuditsFilters.class);
    Page<Audit> page = svc.findPendingByClientId(filters.clientId(), filters.q(), filters.cityId(), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "pendingAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @PutMapping("/api/audits/pending/scheduleDate/{id}")
  public ResponseEntity<Audit> assignAuditors(@PathVariable long id,
      @RequestBody Map<String, LocalDate> reqBody) {
    Optional<Audit> optAudit = svc.getOne(id);
    if (!optAudit.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Audit audit = optAudit.get();
    audit.setScheduledDate(reqBody.get("scheduledDate"));
    svc.update(audit);

    return ResponseEntity.ok().body(audit);
  }
}

record PendingAuditsFilters(Long clientId, Long cityId, String q) {
}
