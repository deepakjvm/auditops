package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import com.adjectus.auditops.audit.dto.AuditResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.audit.dto.ScheduledFilters;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.dto.AvailableVendorDto;

@RestController
public class ScheduledController {
  private final ScheduledService svc;
  private final AuditService auditService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ScheduledController(ScheduledService scheduledService, AuditService auditService) {
    this.svc = scheduledService;
    this.auditService = auditService;
  }

  @GetMapping({"/api/audits/scheduled", "/api/audits/unassigned"})
  public ResponseEntity<List<Audit>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/scheduled/groupedByClient", "/api/audits/unassigned/groupedByClient"})
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id", "a.store.brand.client.id",
            "clientName", "a.store.brand.client.name",
            "auditsCnt", "Count(*)",
            "totalAmount", "Sum(a.proforma.amount)");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ClientListItem> page = svc.getClientLi(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsWithScheduledAudits "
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

  @GetMapping({
    "/api/audits/scheduled/forClient",
    "/api/audits/scheduled/forClient/{clientId}",
    "/api/audits/unassigned/forClient",
    "/api/audits/unassigned/forClient/{clientId}"
  })
  public ResponseEntity<List<Audit>> getForClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "scheduledAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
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

  @GetMapping({
    "/api/audits/scheduled/getAvailableEmployees",
    "/api/audits/assigned/getAvailableEmployees",
    "/api/audits/unassigned/getAvailableEmployees"
  })
  public ResponseEntity<List<InternalAuditor>> getFreeEmployees(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) List<Long> auditIds,
      @RequestParam(required = false) LocalDate scheduledDate) {
    List<Long> effectiveAuditIds = new ArrayList<>();
    if (auditIds != null) {
      effectiveAuditIds.addAll(auditIds);
    }
    LocalDate effectiveDate = scheduledDate;

    String effectiveQ = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("auditIds")) {
          effectiveAuditIds.addAll(parseLongList(root.get("auditIds")));
        }
        if (root.has("scheduledDate") && effectiveDate == null) {
          effectiveDate = LocalDate.parse(root.get("scheduledDate").asText());
        }
        if (root.has("q") && !root.get("q").isNull() && !root.get("q").asText().isBlank()) {
          effectiveQ = root.get("q").asText().trim().toLowerCase();
        }
        if (root.has("id")) {
          List<Long> ids = parseLongList(root.get("id"));
          List<InternalAuditor> emps = svc.getEmployeesByIds(ids, effectiveAuditIds, effectiveDate);
          HttpHeaders headers = new HttpHeaders();
          int size = emps.size();
          long end = size > 0 ? size - 1 : 0;
          headers.add("Content-Range", "availableEmployees 0-" + end + "/" + size);
          return ResponseEntity.ok().headers(headers).body(emps);
        }
      } catch (Exception ignored) {
      }
    }

    List<InternalAuditor> freeEmployees = svc.getFreeEmployees(effectiveAuditIds, effectiveDate);
    if (effectiveQ != null && !effectiveQ.isBlank()) {
      final String q = effectiveQ;
      freeEmployees =
          freeEmployees.stream()
              .filter(
                  e ->
                      (e.getName() != null && e.getName().toLowerCase().contains(q))
                          || (e.getEmail() != null && e.getEmail().toLowerCase().contains(q))
                          || (e.getPhoneNum() != null && e.getPhoneNum().contains(q)))
              .toList();
    }

    HttpHeaders headers = new HttpHeaders();
    int size = freeEmployees.size();
    long end = size > 0 ? size - 1 : 0;
    headers.add("Content-Range", "availableEmployees 0-" + end + "/" + size);

    return ResponseEntity.ok().headers(headers).body(freeEmployees);
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableEmployees/{id}",
    "/api/audits/assigned/getAvailableEmployees/{id}",
    "/api/audits/unassigned/getAvailableEmployees/{id}"
  })
  public ResponseEntity<InternalAuditor> getOneAvailableEmployee(@PathVariable Long id) {
    return svc.getEmployee(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableFreelancers",
    "/api/audits/assigned/getAvailableFreelancers",
    "/api/audits/unassigned/getAvailableFreelancers"
  })
  public ResponseEntity<List<Freelancer>> getFreeFreelancers(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) List<Long> auditIds,
      @RequestParam(required = false) LocalDate scheduledDate) {
    List<Long> effectiveAuditIds = new ArrayList<>();
    if (auditIds != null) {
      effectiveAuditIds.addAll(auditIds);
    }
    LocalDate effectiveDate = scheduledDate;

    String effectiveQ = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("auditIds")) {
          effectiveAuditIds.addAll(parseLongList(root.get("auditIds")));
        }
        if (root.has("scheduledDate") && effectiveDate == null) {
          effectiveDate = LocalDate.parse(root.get("scheduledDate").asText());
        }
        if (root.has("q") && !root.get("q").isNull() && !root.get("q").asText().isBlank()) {
          effectiveQ = root.get("q").asText().trim().toLowerCase();
        }
        if (root.has("id")) {
          List<Long> ids = parseLongList(root.get("id"));
          List<Freelancer> fls = svc.getFreelancersByIds(ids, effectiveAuditIds, effectiveDate);
          HttpHeaders headers = new HttpHeaders();
          int size = fls.size();
          long end = size > 0 ? size - 1 : 0;
          headers.add("Content-Range", "availableFreelancers 0-" + end + "/" + size);
          return ResponseEntity.ok().headers(headers).body(fls);
        }
      } catch (Exception ignored) {
      }
    }

    List<Freelancer> freeFreelancers = svc.getFreeFreelancers(effectiveAuditIds, effectiveDate);
    if (effectiveQ != null && !effectiveQ.isBlank()) {
      final String q = effectiveQ;
      freeFreelancers =
          freeFreelancers.stream()
              .filter(
                  f ->
                      (f.getName() != null && f.getName().toLowerCase().contains(q))
                          || (f.getEmail() != null && f.getEmail().toLowerCase().contains(q))
                          || (f.getPhoneNum() != null && f.getPhoneNum().contains(q)))
              .toList();
    }

    HttpHeaders headers = new HttpHeaders();
    int size = freeFreelancers.size();
    long end = size > 0 ? size - 1 : 0;
    headers.add("Content-Range", "availableFreelancers 0-" + end + "/" + size);

    return ResponseEntity.ok().headers(headers).body(freeFreelancers);
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableFreelancers/{id}",
    "/api/audits/assigned/getAvailableFreelancers/{id}",
    "/api/audits/unassigned/getAvailableFreelancers/{id}"
  })
  public ResponseEntity<Freelancer> getOneAvailableFreelancer(@PathVariable Long id) {
    return svc.getFreelancer(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableVendors",
    "/api/audits/assigned/getAvailableVendors",
    "/api/audits/unassigned/getAvailableVendors"
  })
  public ResponseEntity<List<AvailableVendorDto>> getFreeVendors(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) List<Long> auditIds,
      @RequestParam(required = false) LocalDate scheduledDate) {
    List<Long> effectiveAuditIds = new ArrayList<>();
    if (auditIds != null) {
      effectiveAuditIds.addAll(auditIds);
    }
    LocalDate effectiveDate = scheduledDate;
    String effectiveQ = null;
    List<Long> requestedIds = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("id")) {
          requestedIds = parseLongList(root.get("id"));
        }
        if (root.has("auditIds")) {
          effectiveAuditIds.addAll(parseLongList(root.get("auditIds")));
        }
        if (root.has("scheduledDate") && effectiveDate == null) {
          effectiveDate = LocalDate.parse(root.get("scheduledDate").asText());
        }
        if (root.has("q") && !root.get("q").isNull() && !root.get("q").asText().isBlank()) {
          effectiveQ = root.get("q").asText().trim().toLowerCase();
        }
      } catch (Exception ignored) {
      }
    }

    List<AvailableVendorDto> availableVendors =
        svc.getAvailableVendors(effectiveAuditIds, effectiveDate);

    if (requestedIds != null && !requestedIds.isEmpty()) {
      Set<Long> idSet = new HashSet<>(requestedIds);
      availableVendors = availableVendors.stream().filter(v -> idSet.contains(v.id())).toList();
    }

    if (effectiveQ != null && !effectiveQ.isBlank()) {
      final String q = effectiveQ;
      availableVendors =
          availableVendors.stream()
              .filter(
                  v ->
                      (v.name() != null && v.name().toLowerCase().contains(q))
                          || (v.phoneNum() != null && v.phoneNum().contains(q)))
              .toList();
    }

    HttpHeaders headers = new HttpHeaders();
    int size = availableVendors.size();
    long end = size > 0 ? size - 1 : 0;
    headers.add("Content-Range", "availableVendors 0-" + end + "/" + size);

    return ResponseEntity.ok().headers(headers).body(availableVendors);
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableVendors/{id}",
    "/api/audits/assigned/getAvailableVendors/{id}",
    "/api/audits/unassigned/getAvailableVendors/{id}"
  })
  public ResponseEntity<AvailableVendorDto> getOneAvailableVendor(@PathVariable Long id) {
    return svc.getAvailableVendor(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableVariables",
    "/api/audits/assigned/getAvailableVariables",
    "/api/audits/unassigned/getAvailableVariables"
  })
  public ResponseEntity<List<Variable>> getFreeVariables(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long vendorId,
      @RequestParam(required = false) List<Long> vendorIds,
      @RequestParam(required = false) List<Long> auditIds,
      @RequestParam(required = false) LocalDate scheduledDate) {
    List<Long> effectiveVendorIds = new ArrayList<>();
    if (vendorIds != null) {
      effectiveVendorIds.addAll(vendorIds);
    }
    if (vendorId != null && !effectiveVendorIds.contains(vendorId)) {
      effectiveVendorIds.add(vendorId);
    }
    List<Long> effectiveAuditIds = new ArrayList<>();
    if (auditIds != null) {
      effectiveAuditIds.addAll(auditIds);
    }
    LocalDate effectiveDate = scheduledDate;
    String effectiveQ = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("vendorId")) {
          Long vId = root.get("vendorId").asLong();
          if (!effectiveVendorIds.contains(vId)) {
            effectiveVendorIds.add(vId);
          }
        }
        if (root.has("vendorIds")) {
          effectiveVendorIds.addAll(parseLongList(root.get("vendorIds")));
        }
        if (root.has("auditIds")) {
          effectiveAuditIds.addAll(parseLongList(root.get("auditIds")));
        }
        if (root.has("scheduledDate") && effectiveDate == null) {
          effectiveDate = LocalDate.parse(root.get("scheduledDate").asText());
        }
        if (root.has("q") && !root.get("q").isNull() && !root.get("q").asText().isBlank()) {
          effectiveQ = root.get("q").asText().trim().toLowerCase();
        }
        if (root.has("id")) {
          List<Long> ids = parseLongList(root.get("id"));
          List<Variable> vars = svc.getVariablesByIds(ids, effectiveAuditIds, effectiveDate);
          HttpHeaders headers = new HttpHeaders();
          int size = vars.size();
          long end = size > 0 ? size - 1 : 0;
          headers.add("Content-Range", "availableVariables 0-" + end + "/" + size);
          return ResponseEntity.ok().headers(headers).body(vars);
        }
      } catch (Exception ignored) {
      }
    }

    effectiveVendorIds = effectiveVendorIds.stream().distinct().toList();

    if (effectiveVendorIds.isEmpty()) {
      HttpHeaders headers = new HttpHeaders();
      headers.add("Content-Range", "availableVariables 0-0/0");
      return ResponseEntity.ok().headers(headers).body(List.of());
    }

    List<Variable> freeVariables =
        svc.getFreeVariables(effectiveVendorIds, effectiveAuditIds, effectiveDate);
    if (effectiveQ != null && !effectiveQ.isBlank()) {
      final String q = effectiveQ;
      freeVariables =
          freeVariables.stream()
              .filter(
                  v ->
                      (v.getName() != null && v.getName().toLowerCase().contains(q))
                          || (v.getEmail() != null && v.getEmail().toLowerCase().contains(q))
                          || (v.getPhoneNum() != null && v.getPhoneNum().contains(q)))
              .toList();
    }

    HttpHeaders headers = new HttpHeaders();
    int size = freeVariables.size();
    long end = size > 0 ? size - 1 : 0;
    headers.add("Content-Range", "availableVariables 0-" + end + "/" + size);

    return ResponseEntity.ok().headers(headers).body(freeVariables);
  }

  @GetMapping({
    "/api/audits/scheduled/getAvailableVariables/{id}",
    "/api/audits/assigned/getAvailableVariables/{id}",
    "/api/audits/unassigned/getAvailableVariables/{id}"
  })
  public ResponseEntity<Variable> getOneAvailableVariable(@PathVariable Long id) {
    return svc.getVariable(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping({"/api/audits/scheduled/{id}", "/api/audits/unassigned/{id}"})
  public ResponseEntity<AuditDetailResponse> getOne(@PathVariable long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping({"/api/audits/scheduled/{id:[0-9]+}", "/api/audits/unassigned/{id:[0-9]+}"})
  public AuditResponse assignAuditors(@PathVariable Long id, @RequestBody Map<String, Object> reqBody) {
    if ((reqBody.containsKey("scheduledDate") || reqBody.containsKey("auditDate"))
        && !reqBody.containsKey("employeeIds")
        && !reqBody.containsKey("vendorId")
        && !reqBody.containsKey("vendorIds")
        && !reqBody.containsKey("freelancerIds")) {
      Object dateVal = reqBody.containsKey("auditDate") ? reqBody.get("auditDate") : reqBody.get("scheduledDate");
      LocalDate date = dateVal != null ? LocalDate.parse(dateVal.toString()) : null;
      String reason =
          reqBody.get("reason") != null ? reqBody.get("reason").toString().trim() : null;
      Audit scheduled = svc.setScheduledDate(id, date, reason);
      return auditService.toAuditResponse(scheduled);
    }
    AssignAuditorsRequest assignReq = mapper.convertValue(reqBody, AssignAuditorsRequest.class);
    Audit updated = svc.assignAuditors(
        id,
        assignReq.employeeIds(),
        assignReq.getEffectiveVendorIds(),
        assignReq.variableIds(),
        assignReq.freelancerIds(),
        assignReq.getParsedTimeFrom(),
        assignReq.getParsedTimeTo());
    return auditService.toAuditResponse(updated);
  }

  @GetMapping({
    "/api/audits/scheduled/next7DaysCnt",
    "/api/audits/scheduled/thisWeekCnt",
    "/api/audits/unassigned/next7DaysCnt",
    "/api/audits/unassigned/thisWeekCnt"
  })
  public Long getNext7DaysCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter) {
    Long targetPmId = pmId;
    if (targetPmId == null && filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
        targetPmId = filters.pmId();
      } catch (Exception ignored) {
      }
    }
    return svc.getNext7DaysCount(targetPmId);
  }

  @GetMapping({"/api/audits/scheduled/missedCount", "/api/audits/unassigned/missedCount"})
  public Long getMissedCount() {
    return svc.getMissedCount();
  }

  @GetMapping({"/api/audits/scheduled/count", "/api/audits/unassigned/count"})
  public Long getScheduledCount(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) Boolean isOyo) {
    Boolean filterIsOyo = isOyo;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
        if (filterIsOyo == null && filters.isOyo() != null) {
          filterIsOyo = filters.isOyo();
        }
        if ((pmId != null && filters.pmId() == null) || (filterIsOyo != null && filters.isOyo() == null)) {
          filters =
              new ScheduledFilters(
                  filters.clientId(),
                  filters.q(),
                  filters.cityId(),
                  filters.scheduledDateRange(),
                  filters.brandId(),
                  filters.dateRange(),
                  filters.missed(),
                  pmId != null ? pmId : filters.pmId(),
                  filterIsOyo);
        }
        return svc.getUnassignedCount(filters);
      } catch (Exception ignored) {
      }
    }
    return svc.getScheduledCount(pmId, filterIsOyo);
  }

  @GetMapping({
    "/api/audits/scheduled/aggregates",
    "/api/audits/scheduled/summary",
    "/api/audits/unassigned/aggregates",
    "/api/audits/unassigned/summary"
  })
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    ScheduledFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, ScheduledFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @GetMapping({"/api/audits/scheduled/within2Days", "/api/audits/unassigned/within2Days"})
  public Long getScheduledWithin2Days(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = pmId;
    Boolean targetIsOyo = isOyo;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        ScheduledFilters filters = mapper.readValue(filter, ScheduledFilters.class);
        if (targetPmId == null) {
          targetPmId = filters.pmId();
        }
        if (targetIsOyo == null) {
          targetIsOyo = filters.isOyo();
        }
      } catch (Exception ignored) {
      }
    }
    return svc.getScheduledWithin2Days(targetPmId, targetIsOyo);
  }

  // --- Assigned / Allocated Audits Endpoints ---

  @GetMapping("/api/audits/assigned")
  public ResponseEntity<List<AuditWithAuditors>> getAllAssigned(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    AllocatedFilters filters = mapper.readValue(filter, AllocatedFilters.class);
    Page<AuditWithAuditors> page = svc.getAllocated(filters, pageable);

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
  public ResponseEntity<List<ClientListItem>> getAllAssignedGroupedByClient(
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
    Page<ClientListItem> page = svc.getAllocatedClientLi(filterMap.get("q"), pageable);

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
  public ResponseEntity<List<AuditWithAuditors>> getAssignedForClient(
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
            ? svc.getAllocatedForClient(targetClientId, filters, pageable)
            : svc.getAllocated(filters, pageable);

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

  @GetMapping("/api/audits/assigned/count")
  public Long getAssignedCount(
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
        return svc.getAllocatedAggregates(filters).auditsCount();
      } catch (Exception ignored) {
      }
    }
    return svc.getAllocatedCount(pmId);
  }

  @GetMapping({"/api/audits/assigned/aggregates", "/api/audits/assigned/summary"})
  public ResponseEntity<AuditSummaryResponse> getAssignedAggregates(
      @RequestParam(required = false) String filter) {
    AllocatedFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, AllocatedFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAllocatedAggregates(filters));
  }

  @GetMapping("/api/audits/assigned/{id}")
  public ResponseEntity<AuditDetailResponse> getOneAssigned(@PathVariable Long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/assigned/{id:[0-9]+}")
  public AuditResponse reassignAuditors(@PathVariable Long id, @RequestBody Map<String, Object> reqBody) {
    if ((reqBody.containsKey("scheduledDate") || reqBody.containsKey("auditDate"))
        && !reqBody.containsKey("employeeIds")
        && !reqBody.containsKey("vendorId")
        && !reqBody.containsKey("vendorIds")
        && !reqBody.containsKey("freelancerIds")) {
      Object dateVal = reqBody.containsKey("auditDate") ? reqBody.get("auditDate") : reqBody.get("scheduledDate");
      LocalDate date =
          (dateVal != null && !dateVal.toString().isBlank())
              ? LocalDate.parse(dateVal.toString())
              : null;
      String reason =
          reqBody.get("reason") != null ? reqBody.get("reason").toString().trim() : null;
      Audit scheduled = svc.setScheduledDate(id, date, reason);
      return auditService.toAuditResponse(scheduled);
    }
    AssignAuditorsRequest assignReq = mapper.convertValue(reqBody, AssignAuditorsRequest.class);
    Audit updated = svc.assignAuditors(
        id,
        assignReq.employeeIds(),
        assignReq.getEffectiveVendorIds(),
        assignReq.variableIds(),
        assignReq.freelancerIds(),
        assignReq.getParsedTimeFrom(),
        assignReq.getParsedTimeTo());
    return auditService.toAuditResponse(updated);
  }
}
