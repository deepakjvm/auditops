package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AllocatedFilters;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class AllocatedController {
  private final AllocatedService svc;
  private final AuditService auditService;
  private final ScheduledService scheduledService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AllocatedController(
      AllocatedService allocatedService,
      AuditService auditService,
      ScheduledService scheduledService) {
    this.svc = allocatedService;
    this.auditService = auditService;
    this.scheduledService = scheduledService;
  }

  @GetMapping("/api/audits/assigned")
  public ResponseEntity<List<AuditWithAuditors>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    AllocatedFilters filters = mapper.readValue(filter, AllocatedFilters.class);
    Page<AuditWithAuditors> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end =
        page.getNumberOfElements() > 0
            ? (rangeValues[0] + page.getNumberOfElements() - 1)
            : rangeValues[0];
    headers.add(
        "Content-Range",
        "assignedAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/assigned/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id", "a.store.brand.client.id",
            "clientName", "a.store.brand.client.name",
            "auditsCnt", "Count(*)",
            "totalAmount", "Sum(a.proforma.amount)",
            "latestAssignedAt", "Max(a.assignedAt)");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ClientListItem> page = svc.getClientLi(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsWithAssignedAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/assigned/forClient", "/api/audits/assigned/forClient/{clientId}"})
  public ResponseEntity<List<AuditWithAuditors>> getForClient(
      @PathVariable(required = false) Long clientId,
      @RequestParam String range,
      @RequestParam String sort,
      @RequestParam String filter)
      throws Exception {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    Sort sorting =
        parsedSort[1].equals("ASC")
            ? Sort.by(parsedSort[0]).ascending()
            : Sort.by(parsedSort[0]).descending();

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    AllocatedFilters filters = mapper.readValue(filter, AllocatedFilters.class);
    Long targetClientId =
        clientId != null ? clientId : (filters != null ? filters.clientId() : null);
    Page<AuditWithAuditors> page =
        targetClientId != null
            ? svc.getForClient(targetClientId, filters, pageable)
            : svc.getAll(filters, pageable);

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

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    return parsedSort[1].equals("ASC")
        ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
        : Sort.by(fieldMap.get(parsedSort[0])).descending();
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }

  @GetMapping("/api/audits/assigned/count")
  public Long getAllocatedCount(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId) {
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        AllocatedFilters filters = mapper.readValue(filter, AllocatedFilters.class);
        if (pmId != null && filters.pmId() == null) {
          filters =
              new AllocatedFilters(
                  filters.clientId(),
                  filters.q(),
                  filters.cityId(),
                  filters.scheduledDateRange(),
                  filters.vendorId(),
                  filters.employeeId(),
                  filters.freelancerId(),
                  filters.variableId(),
                  filters.brandId(),
                  filters.dateRange(),
                  filters.status(),
                  pmId);
        }
        return svc.getAggregates(filters).auditsCount();
      } catch (Exception ignored) {
      }
    }
    return svc.getAllocatedCount(pmId);
  }

  @GetMapping({"/api/audits/assigned/aggregates", "/api/audits/assigned/summary"})
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    AllocatedFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, AllocatedFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @GetMapping("/api/audits/assigned/{id}")
  public ResponseEntity<AuditDetailResponse> getOne(@PathVariable Long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/assigned/{id}")
  public Audit reassignAuditors(@PathVariable Long id, @RequestBody Map<String, Object> reqBody) {
    if (reqBody.containsKey("scheduledDate")
        && !reqBody.containsKey("employeeIds")
        && !reqBody.containsKey("vendorId")
        && !reqBody.containsKey("vendorIds")
        && !reqBody.containsKey("freelancerIds")) {
      Object dateVal = reqBody.get("scheduledDate");
      LocalDate date =
          (dateVal != null && !dateVal.toString().isBlank())
              ? LocalDate.parse(dateVal.toString())
              : null;
      String reason =
          reqBody.get("reason") != null ? reqBody.get("reason").toString().trim() : null;
      return scheduledService.setScheduledDate(id, date, reason);
    }
    AssignAuditorsRequest assignReq = mapper.convertValue(reqBody, AssignAuditorsRequest.class);
    return scheduledService.assignAuditors(
        id,
        assignReq.employeeIds(),
        assignReq.getEffectiveVendorIds(),
        assignReq.variableIds(),
        assignReq.freelancerIds(),
        assignReq.getParsedTimeFrom(),
        assignReq.getParsedTimeTo());
  }

  @PutMapping({
    "/api/audits/assigned/bulk-assign",
    "/api/audits/assigned/bulk",
    "/api/audits/assigned"
  })
  public List<Audit> reassignAuditorsBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    if (reqBody.containsKey("scheduledDate")
        && !reqBody.containsKey("employeeIds")
        && !reqBody.containsKey("vendorId")
        && !reqBody.containsKey("vendorIds")
        && !reqBody.containsKey("freelancerIds")) {
      Object dateVal = reqBody.get("scheduledDate");
      LocalDate date =
          (dateVal != null && !dateVal.toString().isBlank())
              ? LocalDate.parse(dateVal.toString())
              : null;
      String reason =
          reqBody.get("reason") != null ? reqBody.get("reason").toString().trim() : null;
      return scheduledService.rescheduleAuditsBulk(auditIds, date, reason);
    }
    AssignAuditorsRequest assignReq = mapper.convertValue(reqBody, AssignAuditorsRequest.class);
    return scheduledService.assignAuditorsBulk(
        auditIds,
        assignReq.employeeIds(),
        assignReq.getEffectiveVendorIds(),
        assignReq.variableIds(),
        assignReq.freelancerIds(),
        assignReq.getParsedTimeFrom(),
        assignReq.getParsedTimeTo());
  }

  private List<Long> parseLongList(JsonNode node) {
    List<Long> list = new ArrayList<>();
    if (node == null || node.isNull()) return list;
    if (node.isArray()) {
      for (JsonNode item : node) {
        if (item.isNumber()) {
          list.add(item.asLong());
        } else if (item.isTextual() && !item.asText().isBlank()) {
          try {
            list.add(Long.parseLong(item.asText().trim()));
          } catch (NumberFormatException ignored) {
          }
        }
      }
    } else if (node.isNumber()) {
      list.add(node.asLong());
    } else if (node.isTextual() && !node.asText().isBlank()) {
      for (String s : node.asText().split(",")) {
        if (!s.isBlank()) {
          try {
            list.add(Long.parseLong(s.trim()));
          } catch (NumberFormatException ignored) {
          }
        }
      }
    }
    return list;
  }
}
