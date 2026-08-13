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

import com.adjectus.silver.service.InternalEmpService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.InternalEmployee;
import com.adjectus.silver.dto.InternalEmpRequest;

@RestController
public class InternalEmpController {
  private final InternalEmpService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public InternalEmpController(InternalEmpService internalEmpService) {
    this.svc = internalEmpService;
  }

  @GetMapping("/api/internalEmployees")
  public ResponseEntity<List<InternalEmployee>> getAll(@RequestParam(required = false) String range,
      @RequestParam(required = false) String sort, @RequestParam(required = false) String filter) throws Exception {
    if (!filter.equals("{}")) {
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

    Page<InternalEmployee> page = svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "internal employees " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/internalEmployees/{id}")
  public ResponseEntity<InternalEmployee> getOne(@PathVariable long id) {
    Optional<InternalEmployee> optional = svc.getOne(id);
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
  public ResponseEntity<InternalEmployee> create(@RequestBody InternalEmpRequest reqBody) throws URISyntaxException {
    InternalEmployee createdEmployee = svc.create(new InternalEmployee(
        null,
        reqBody.firstName(),
        reqBody.lastName(),
        reqBody.maidenName(),
        reqBody.age(),
        reqBody.gender(),
        reqBody.email()));
    return ResponseEntity.created(new URI("/api/internalEmployees/" + createdEmployee.getId()))
        .body(createdEmployee);
  }

  @PutMapping("/api/internalEmployees/{id}")
  public ResponseEntity<InternalEmployee> update(@PathVariable long id, @RequestBody InternalEmpRequest reqBody)
      throws URISyntaxException {
    Optional<InternalEmployee> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    InternalEmployee updatedAuditor = svc.update(new InternalEmployee(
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
  public ResponseEntity<InternalEmployee> delete(@PathVariable long id) {
    Optional<InternalEmployee> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
