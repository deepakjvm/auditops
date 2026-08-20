package com.adjectus.silver.controller;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.adjectus.silver.service.AuditService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.Ongoing;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import com.adjectus.silver.repository.VendorRepository;
import com.adjectus.silver.repository.OngoingRepository;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.dto.PendingAuditRequest;
import com.adjectus.silver.dto.PendingClientLi;

@RestController
public class PendingAuditController {
  private final AuditService svc;
  private final EmployeeRepository employeeRepo;
  private final VendorRepository vendorRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final OngoingRepository ongoingRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  public PendingAuditController(AuditService auditService, VendorRepository vendorRepository,
      EmployeeRepository employeeRepository, AssignedEmpRepository assignedEmpRepository,
      OngoingRepository ongoingRepository) {
    this.svc = auditService;
    this.vendorRepo = vendorRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.ongoingRepo = ongoingRepository;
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
  //     throws IOException {
  //   return svc.createFromExcel(excel);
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
  public ResponseEntity<Audit> assignAuditors(@PathVariable long id, @RequestBody PendingAuditRequest reqBody) {
    Optional<Audit> optAudit = svc.getOne(id);
    if (!optAudit.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Ongoing ongoing = new Ongoing(null, reqBody.scheduledDate(), null, null);
    ongoingRepo.save(ongoing);

    Audit audit = optAudit.get();
    audit.setOngoing(ongoing);
    svc.update(audit);

    return ResponseEntity.ok().body(audit);
  }
}

record PendingAuditsFilters(Long clientId, Long cityId, String q) {
}
