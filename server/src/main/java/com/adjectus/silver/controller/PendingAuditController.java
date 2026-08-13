package com.adjectus.silver.controller;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.adjectus.silver.service.AssignedIntEmpService;
import com.adjectus.silver.service.AuditService;
import com.adjectus.silver.service.InternalEmpService;
import com.adjectus.silver.service.VendorService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.InternalEmployee;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.entity.AssignedInternalEmployee;
import com.adjectus.silver.dto.PendingAuditRequest;
import com.adjectus.silver.dto.PendingClientLi;

@RestController
public class PendingAuditController {
  private final AuditService svc;
  private final AssignedIntEmpService assignedIntEmpSvc;
  private final InternalEmpService internalEmpSvc;
  private final VendorService vendorSvc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public PendingAuditController(AuditService auditorService, AssignedIntEmpService assignedIntEmpService,
      InternalEmpService internalEmpService, VendorService vendorService) {
    this.svc = auditorService;
    this.assignedIntEmpSvc = assignedIntEmpService;
    this.internalEmpSvc = internalEmpService;
    this.vendorSvc = vendorService;
  }

  @PostMapping("/api/audits/import")
  public List<Audit> importExcel(@RequestParam("excel") MultipartFile excel) throws IOException {
    return svc.createFromExcel(excel);
  }

  @GetMapping("/api/pendingAudits")
  public ResponseEntity<List<PendingClientLi>> getPendingAuditsByClient(@RequestParam String range,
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

  @GetMapping("/api/pendingAudits/forClient")
  public ResponseEntity<List<Audit>> getPendingClients(@RequestParam String range,
      @RequestParam String sort, @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    JsonNode clientIdJson = mapper.readTree(filter)
        .properties()
        .iterator()
        .next()
        .getValue();
    long clientId = mapper.convertValue(clientIdJson, Long.class);
    Page<Audit> page = svc.findByClientId(pageable, clientId);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clients " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/pendingAudits/{id}")
  public ResponseEntity<Audit> findById(@PathVariable long id) {
    return svc.findById(id).map((audit) -> ResponseEntity.ok().body(audit))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping("/api/pendingAudits/getAvailableInternalEmployees")
  public ResponseEntity<List<InternalEmployee>> getFreeInternalEmployees() {
    List<InternalEmployee> alreadyAssigned = assignedIntEmpSvc.getEmployees();
    List<InternalEmployee> all = internalEmpSvc.findAll();

    Set<Long> alreadyAssignedIds = alreadyAssigned.stream()
        .map(InternalEmployee::getId)
        .collect(Collectors.toSet());

    List<InternalEmployee> free = all.stream().filter((emp) -> !alreadyAssignedIds.contains(emp.getId())).toList();

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "availableInternalEmployees " + "1" + "-" +
            free.size() +
            "/" + free.size());

    return ResponseEntity.ok().headers(headers).body(free);
  }

  @PutMapping("/api/pendingAudits/{id}")
  public ResponseEntity<Audit> assignAuditors(@PathVariable long id, @RequestBody PendingAuditRequest reqBody) {
    Optional<Audit> optAudit = svc.findById(id);
    if (!optAudit.isPresent()) {
      return ResponseEntity.notFound().build();
    }
    Audit audit = optAudit.get();

    Long vendorId = reqBody.vendorId();
    if (vendorId != null) {
      Optional<Vendor> optVendor = vendorSvc.findById(vendorId);
      if (!optVendor.isPresent()) {
        return ResponseEntity.notFound().build();
      }

      audit.setVendor(optVendor.get());
    }

    List<Long> internalEmployeeIds = reqBody.internalEmployeeIds();
    List<InternalEmployee> foundEmployees = internalEmpSvc.findAllById(internalEmployeeIds);
    if (foundEmployees.size() < internalEmployeeIds.size()) {
      return ResponseEntity.notFound().build();
    }

    assignedIntEmpSvc.createMultiple(foundEmployees.stream()
      .map((emp) -> new AssignedInternalEmployee(null, audit, emp))
      .toList());

    if (vendorId != null) {
      Audit updatedAudit = svc.update(audit);
      return ResponseEntity.ok().body(updatedAudit);
    }
    return ResponseEntity.ok().body(audit);
  }
}
