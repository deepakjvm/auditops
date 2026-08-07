package com.adjectus.silver.controller;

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

import com.adjectus.silver.service.AuditorService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Auditor;
import com.adjectus.silver.dto.AuditorRequest;

@RestController
public class AuditorController {
  private final AuditorService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditorController(AuditorService auditorService) {
    this.svc = auditorService;
  }

  @GetMapping("/api/internalEmployees")
  public ResponseEntity<List<Auditor>> getAll(@RequestParam(required = false) String range,
      @RequestParam(required = false) String sort, @RequestParam(required = false) String filter) throws Exception {
    if (!filter.equals("{}")) {
      System.out.println(filter);
      JsonNode root = mapper.readTree(filter);
      Map.Entry<String, JsonNode> entry = root.properties().iterator().next();
      if (entry.getKey().equals("id")) {
        List<Long> ids = mapper.convertValue(entry.getValue(), new TypeReference<List<Long>>() {
        });
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
    }

    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<Auditor> page = svc.getAll(pageable);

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

  @GetMapping("/api/internalEmployees/{id}")
  public ResponseEntity<Auditor> getOne(@PathVariable long id) {
    Optional<Auditor> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      return ResponseEntity
          .notFound()
          .build();
    }
    return ResponseEntity
        .ok()
        .body(optional.get());
  }

  @PostMapping("/api/internalEmployees")
  public ResponseEntity<Auditor> create(@RequestBody AuditorRequest reqBody) throws URISyntaxException {
    Auditor createdAuditor = svc.create(new Auditor(
        null,
        reqBody.firstName(),
        reqBody.lastName(),
        reqBody.maidenName(),
        reqBody.age(),
        reqBody.gender(),
        reqBody.email()));
    return ResponseEntity.created(new URI("/api/internalEmployees/" + createdAuditor.getId()))
        .body(createdAuditor);
  }

  @PutMapping("/api/internalEmployees/{id}")
  public ResponseEntity<Auditor> update(@PathVariable long id, @RequestBody AuditorRequest reqBody)
      throws URISyntaxException {
    Optional<Auditor> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Auditor updatedAuditor = svc.update(new Auditor(
        id,
        reqBody.firstName(),
        reqBody.lastName(),
        reqBody.maidenName(),
        reqBody.age(),
        reqBody.gender(),
        reqBody.email()));
    return ResponseEntity.ok().body(updatedAuditor);
  }

  @DeleteMapping("/api/internalEmployees/{id}")
  public ResponseEntity<Auditor> delete(@PathVariable long id) {
    Optional<Auditor> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
