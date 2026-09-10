package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.AllocatedFilters;
import com.adjectus.silver.dto.response.AuditWithAuditors;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.service.AllocatedService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

@RestController
public class AllocatedController {
  private final AllocatedService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AllocatedController(AllocatedService allocatedService) {
    this.svc = allocatedService;
  }

  @GetMapping("/api/audits/assigned/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Map<String, String> fieldMap =
        Map.of(
            "id",
            "a.store.brand.client.id",
            "clientName",
            "a.store.brand.client.name",
            "auditsCnt",
            "Count(*)",
            "clientRbmNum",
            "a.store.brand.client.regionalBizMgr",
            "clientRbm",
            "a.store.brand.client.rbmNum");
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    Sort sorting =
        parsedSort[1].equals("ASC")
            ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
            : Sort.by(fieldMap.get(parsedSort[0])).descending();
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    Pageable pageable = PageRequest.of((int) pageNumber, (int) pageSize, sorting);
    Page<ClientListItem> page = svc.getClientLi(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "assignedAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/assigned/forClient")
  public ResponseEntity<List<AuditWithAuditors>> getForClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    AllocatedFilters filters = mapper.readValue(filter, AllocatedFilters.class);
    Page<AuditWithAuditors> page = svc.findAllocatedForClient(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "allocatedAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/assigned/count")
  public Long getAllocatedCount() {
    return svc.getAllocatedCount();
  }
}
