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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.AssignedIntEmpService;
import com.adjectus.silver.service.AuditService;
import com.adjectus.silver.service.ClientService;
import com.adjectus.silver.service.InternalEmpService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Audit;

@RestController
public class AuditController {
  private final AuditService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditController(AuditService auditorService, ClientService clientService,
      AssignedIntEmpService assignedIntEmpService, InternalEmpService internalEmpService) {
    this.svc = auditorService;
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
    Optional<Audit> optional = svc.findById(id);
    if (!optional.isPresent()) {
      return ResponseEntity
          .notFound()
          .build();
    }
    return ResponseEntity
        .ok()
        .body(optional.get());
  }
}
