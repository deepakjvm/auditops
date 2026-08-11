package com.adjectus.silver.controller;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.adjectus.silver.service.AuditService;
import com.adjectus.silver.service.ClientService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.dto.AuditRequest;
import com.adjectus.silver.dto.PendingClientAudit;
import com.adjectus.silver.dto.PendingClientLi;
import com.adjectus.silver.dto.PendingClientShow;

@RestController
public class AuditController {
  private final AuditService svc;
  private final ClientService clientSvc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditController(AuditService auditorService, ClientService clientService) {
    this.svc = auditorService;
    this.clientSvc = clientService;
  }

  @GetMapping("/api/audits")
  public ResponseEntity<List<Audit>> getAll(@RequestParam(required = false) String range,
      @RequestParam(required = false) String sort, @RequestParam(required = false) String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<Audit> page;

    if (!filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      Map.Entry<String, JsonNode> entry = root.properties().iterator().next();

      if (entry.getKey().equals("client_id")) {
        long clientId = mapper.convertValue(entry.getValue(), Long.class);
        page = svc.findByClientId(pageable, clientId);
      } else {
        page = svc.getAllWithFilter(pageable, entry.getKey(),
            mapper.convertValue(entry.getValue(), Object.class));
      }
    } else {
      page = svc.getAll(pageable);
    }

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "auditors " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/{id}")
  public ResponseEntity<Audit> getOne(@PathVariable long id) {
    Optional<Audit> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      return ResponseEntity
          .notFound()
          .build();
    }
    return ResponseEntity
        .ok()
        .body(optional.get());
  }

  @PostMapping("/api/audits")
  public ResponseEntity<Audit> create(@RequestBody AuditRequest reqBody) throws URISyntaxException {
    Optional<Client> optional = clientSvc.getOne(reqBody.clientId());
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }

    Audit createdAudit = svc.create(new Audit(
        null,
        reqBody.partyName(),
        reqBody.distributorId(),
        reqBody.contactNum(),
        reqBody.email(),
        reqBody.type(),
        reqBody.state(),
        reqBody.city(),
        reqBody.zone(),
        reqBody.address(),
        reqBody.isPending(),
        optional.get()));
    return ResponseEntity.created(new URI("/api/auditors/" + createdAudit.getId()))
        .body(createdAudit);
  }

  @PutMapping("/api/audits/{id}")
  public ResponseEntity<Audit> update(@PathVariable long id, @RequestBody AuditRequest reqBody)
      throws URISyntaxException {
    Optional<Audit> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Audit updatedAudit = svc.update(new Audit(
        id,
        reqBody.partyName(),
        reqBody.distributorId(),
        reqBody.contactNum(),
        reqBody.email(),
        reqBody.type(),
        reqBody.state(),
        reqBody.city(),
        reqBody.zone(),
        reqBody.address(),
        reqBody.isPending(),
        optional.get().getClient()));
    return ResponseEntity.ok().body(updatedAudit);
  }

  @DeleteMapping("/api/audits/{id}")
  public ResponseEntity<Audit> delete(@PathVariable long id) {
    Optional<Audit> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }

  @PostMapping("/api/audits/import")
  public List<Audit> importExcel(@RequestParam("excel") MultipartFile excel) throws IOException {
    return svc.createFromExcel(excel);
  }

  @GetMapping("/api/audits/pendingGroupByClient")
  public ResponseEntity<List<PendingClientLi>> getPendingAuditsClients(@RequestParam String range,
      @RequestParam String sort) throws Exception {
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
        "audits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/pendingGroupByClient/{id}")
  public ResponseEntity<PendingClientShow> getClientAudits(@PathVariable long id) {
    Optional<Client> optional = clientSvc.getOne(id);
    if (!optional.isPresent()) {
      return ResponseEntity
          .notFound()
          .build();
    }
    Client client = optional.get();
    List<Audit> audits = svc.findByClientId(client.getId());
    List<PendingClientAudit> auditsDto = audits.stream().map((audit) -> new PendingClientAudit(audit.getId(),
      audit.getPartyName(),
      audit.getDistributorId(),
      audit.getContactNum(),
      audit.getEmail(),
      audit.getType(),
      audit.getState(),
      audit.getCity(),
      audit.getZone(),
      audit.getAddress())).toList();
    PendingClientShow pendingClientShow = new PendingClientShow(client.getId(), client.getName(),
        client.getRegionalBizMgr(), client.getRbmNum(), auditsDto);
    return ResponseEntity
        .ok()
        .body(pendingClientShow);
  }
}
