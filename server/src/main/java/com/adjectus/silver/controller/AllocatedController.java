package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.dto.AllocatedClientLi;
import com.adjectus.silver.dto.AuditWithAuditors;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.service.AllocatedService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.databind.ObjectMapper;

@RestController
public class AllocatedController {
  private final AllocatedService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AllocatedController(AllocatedService allocatedService) {
    this.svc = allocatedService;
  }

  @GetMapping("/api/audits/assigned")
  public ResponseEntity<List<AllocatedClientLi>> getAll(@RequestParam String range, @RequestParam String sort,
      @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<AllocatedClientLi> page = svc.getAllocatedClientsLi(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "allocatedAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/audits/assigned/forClient")
  public ResponseEntity<List<AuditWithAuditors>> getForClient(@RequestParam String range,
      @RequestParam String sort, @RequestParam String filter) throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    AllocatedFilter filters = mapper.readValue(filter, AllocatedFilter.class);
    Page<AuditWithAuditors> page = svc.findAllocatedByClientId(filters.clientId(), filters.q(), filters.cityId(),
        pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "allocatedAudits " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }
}

record AllocatedFilter(Long clientId, Long cityId, String q) {
}
