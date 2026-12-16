package com.adjectus.auditops.audit;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditKpisResponse;
import com.adjectus.auditops.audit.dto.AuditResponse;
import com.adjectus.auditops.audit.dto.AuditQcMediaResponse;
import com.adjectus.auditops.audit.dto.AuditReschedulingResponse;
import com.adjectus.auditops.audit.dto.AuditSelfiesResponse;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.AgGridFilterSupport;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.proforma.ProformaService;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.security.SecurityUtils;

@RestController
public class AuditController {
  private final AuditService svc;
  private final ProjectMgrRepository projectMgrRepo;
  private final AuditorService auditorService;
  private final AuditUpdateService auditUpdateService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public AuditController(
      AuditService auditService,
      ProjectMgrRepository projectMgrRepo,
      AuditorService auditorService,
      AuditUpdateService auditUpdateService) {
    this.svc = auditService;
    this.projectMgrRepo = projectMgrRepo;
    this.auditorService = auditorService;
    this.auditUpdateService = auditUpdateService;
  }

  private Long parsePmIdFilter(String filter, Long pmId) {
    if (pmId != null) {
      return pmId;
    }
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("pmId") && !node.get("pmId").isNull()) {
        return node.get("pmId").asLong();
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  private String resolveTargetPmEmail(String filter, Long pmId) {
    if (!SecurityUtils.isCurrentUserBusinessHead()) {
      return null;
    }
    Long targetPmId = parsePmIdFilter(filter, pmId);
    if (targetPmId != null) {
      return projectMgrRepo
          .findById(targetPmId)
          .map(com.adjectus.auditops.auth.ProjectManager::getEmail)
          .orElse(null);
    }
    return null;
  }

  private Boolean parseIsOyoFilter(String filter, Boolean isOyo) {
    if (isOyo != null) {
      return isOyo;
    }
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode node = mapper.readTree(filter);
        if (node.has("isOyo") && !node.get("isOyo").isNull()) {
          return node.get("isOyo").asBoolean();
        }
      } catch (Exception ignored) {
      }
    }
    return null;
  }

  @GetMapping("/api/audits")
  public ResponseEntity<List<AuditResponse>> getAllAudits(
      @RequestParam(required = false, defaultValue = "[0,49]") String range,
      @RequestParam(required = false, defaultValue = "[\"auditDate\",\"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter,
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) Boolean isOyo)
      throws Exception {
    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 49};
    String[] parsedSort =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort2(sort)
            : new String[] {"auditDate", "DESC"};
    String sortField = parsedSort != null && parsedSort.length > 0 ? parsedSort[0] : "auditDate";
    String sortDir = parsedSort != null && parsedSort.length > 1 ? parsedSort[1] : "DESC";

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 50;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Specification<Audit> spec =
        buildAuditSpecification(filter, pmId, isOyo, true)
            .and(AuditSpecifications.withSort(sortField, sortDir));

    Page<AuditResponse> page = svc.getAllAudits(spec, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "audits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/kpis", "/api/audits/stats"})
  public ResponseEntity<AuditKpisResponse> getAuditKpis(
      @RequestParam(required = false, defaultValue = "{}") String filter,
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) Boolean isOyo)
      throws Exception {
    Specification<Audit> spec = buildAuditSpecification(filter, pmId, isOyo, false);
    return ResponseEntity.ok(svc.getAuditKpis(spec));
  }

  private Specification<Audit> buildAuditSpecification(
      String filter, Long pmId, Boolean isOyo, boolean includeStatus) throws Exception {
    Specification<Audit> spec = Specification.where(AuditSpecifications.scopeToCurrentUser());

    Boolean effectiveIsOyo = parseIsOyoFilter(filter, isOyo);
    if (effectiveIsOyo != null && SecurityUtils.isCurrentUserBusinessHead()) {
      spec = spec.and(Boolean.TRUE.equals(effectiveIsOyo)
          ? AuditSpecifications.isOyoPool()
          : AuditSpecifications.isNotOyoPool());
    }

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode node = mapper.readTree(filter);

      if (node.has("id") && !node.get("id").isNull()) {
        if (node.get("id").isArray()) {
          List<Long> ids = mapper.convertValue(node.get("id"), new TypeReference<List<Long>>() {});
          spec = spec.and((root, query, cb) -> root.get("id").in(ids));
        } else {
          Long id = node.get("id").asLong();
          spec = spec.and((root, query, cb) -> cb.equal(root.get("id"), id));
        }
      }

      if (includeStatus
          && node.has("status")
          && !node.get("status").isNull()
          && !node.get("status").asText().isBlank()) {
        spec = spec.and(AuditSpecifications.hasStatus(node.get("status").asText()));
      }

      if (node.has("needsAttention") && !node.get("needsAttention").isNull()) {
        String na = node.get("needsAttention").asText().trim();
        if ("unassigned2Days".equalsIgnoreCase(na)) {
          spec = spec.and(AuditSpecifications.isUnassigned()).and(AuditSpecifications.isScheduledWithin2Days());
        } else if ("unscheduled7Days".equalsIgnoreCase(na)) {
          spec = spec.and(AuditSpecifications.isUnscheduled()).and(AuditSpecifications.wasRequested7DaysAgo());
        }
      }

      if (node.has("clientId") && !node.get("clientId").isNull()) {
        spec = spec.and(AuditSpecifications.hasClientId(node.get("clientId").asLong()));
      }

      if (node.has("cityId") && !node.get("cityId").isNull()) {
        spec = spec.and(AuditSpecifications.hasCityId(node.get("cityId").asLong()));
      }

      if (node.has("brandId") && !node.get("brandId").isNull()) {
        spec = spec.and(AuditSpecifications.hasBrandId(node.get("brandId").asLong()));
      }

      if (node.has("vendorId") && !node.get("vendorId").isNull()) {
        spec = spec.and(AuditSpecifications.hasVendorId(node.get("vendorId").asLong()));
      }

      if (node.has("employeeId") && !node.get("employeeId").isNull()) {
        spec = spec.and(AuditSpecifications.hasEmployeeId(node.get("employeeId").asLong()));
      }

      if (node.has("zone") && !node.get("zone").isNull() && !node.get("zone").asText().isBlank()) {
        spec = spec.and(AuditSpecifications.hasZone(node.get("zone").asText().trim()));
      }

      if (node.has("storeType") && !node.get("storeType").isNull() && !node.get("storeType").asText().isBlank()) {
        spec = spec.and(AuditSpecifications.hasStoreType(node.get("storeType").asText().trim()));
      }

      if (node.has("proformaId") && !node.get("proformaId").isNull()) {
        spec = spec.and(AuditSpecifications.hasProformaId(node.get("proformaId").asLong()));
      }

      Long effectivePmId = parsePmIdFilter(filter, pmId);
      if (effectivePmId != null && SecurityUtils.isCurrentUserBusinessHead()) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(effectivePmId));
      }

      if (node.has("q") && !node.get("q").isNull() && !node.get("q").asText().isBlank()) {
        String q = node.get("q").asText().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }

      if (node.has("createdDateRange") && !node.get("createdDateRange").isNull()) {
        DateRange createdRange = mapper.treeToValue(node.get("createdDateRange"), DateRange.class);
        if (createdRange != null && (createdRange.from() != null || createdRange.to() != null)) {
          spec = spec.and(AuditSpecifications.hasCreationDateBetween(createdRange));
        }
      }

      DateRange dateRange = parseDateRangeFilter(filter);
      if (dateRange != null && !node.has("createdDateRange")) {
        spec = spec.and(AuditSpecifications.hasAuditDateBetween(dateRange));
      }

      Map<String, JsonNode> gridFilters = AgGridFilterSupport.parseGridFilters(node);
      if (!gridFilters.isEmpty()) {
        if (!includeStatus && gridFilters.containsKey("status")) {
          Map<String, JsonNode> withoutStatus = new java.util.LinkedHashMap<>(gridFilters);
          withoutStatus.remove("status");
          spec = spec.and(AuditSpecifications.withGridFilters(withoutStatus));
        } else {
          spec = spec.and(AuditSpecifications.withGridFilters(gridFilters));
        }
      }
    }

    return spec;
  }

  @GetMapping({"/api/audits/pendingCompletionCount", "/api/audits/pending-completion/count", "/api/audits/pendingCount"})
  public Long getPendingCompletionCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    DateRange dateRange = parseDateRangeFilter(filter);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getPendingCompletionCount(targetPmId, dateRange, targetIsOyo);
  }

  @GetMapping({"/api/audits/rescheduledCount", "/api/audits/rescheduled/count"})
  public Long getRescheduledCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    DateRange dateRange = parseDateRangeFilter(filter);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getRescheduledAuditsCount(targetPmId, dateRange, targetIsOyo);
  }

  @GetMapping({"/api/audits/unassignedWithin2Days", "/api/audits/unassigned/within2Days"})
  public Long getUnassignedWithin2Days(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getUnassignedWithin2Days(targetPmId, targetIsOyo);
  }

  @GetMapping("/api/audits/unscheduled/count")
  public Long getUnscheduledCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getUnscheduledCount(targetPmId, targetIsOyo);
  }

  @GetMapping("/api/audits/unscheduled/for7Days")
  public Long getUnscheduledFor7Days(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getUnscheduledFor7Days(targetPmId, targetIsOyo);
  }

  @GetMapping("/api/audits/todayCount")
  public Long getTodayCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getTodayCount(targetPmId, targetIsOyo);
  }

  @GetMapping("/api/audits/tomorrowCount")
  public Long getTomorrowCount(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = parsePmIdFilter(filter, pmId);
    Boolean targetIsOyo = parseIsOyoFilter(filter, isOyo);
    return svc.getTomorrowCount(targetPmId, targetIsOyo);
  }

  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      JsonNode rangeNode = null;
      if (node.has("dateRange") && !node.get("dateRange").isNull()) {
        rangeNode = node.get("dateRange");
      } else if (node.has("scheduledDateRange") && !node.get("scheduledDateRange").isNull()) {
        rangeNode = node.get("scheduledDateRange");
      }
      if (rangeNode != null && !rangeNode.isNull()) {
        LocalDate from =
            rangeNode.has("from")
                    && !rangeNode.get("from").isNull()
                    && !rangeNode.get("from").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("from").asText().trim())
                : null;
        LocalDate to =
            rangeNode.has("to")
                    && !rangeNode.get("to").isNull()
                    && !rangeNode.get("to").asText().isBlank()
                ? LocalDate.parse(rangeNode.get("to").asText().trim())
                : null;
        if (from != null || to != null) {
          return new DateRange(from, to != null ? to : from);
        }
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @GetMapping("/api/audits/byCity")
  public ResponseEntity<List<CityCount>> getAuditsByCity(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);
    List<CityCount> list = svc.getAuditsByCity(sorting, dateRange, targetPmEmail);
    Map<String, JsonNode> gridFilters = AgGridFilterSupport.parseGridFilters(mapper, filter);
    if (!gridFilters.isEmpty()) {
      list =
          AgGridFilterSupport.filterList(
              list,
              gridFilters,
              colId ->
                  switch (colId) {
                    case "city" -> CityCount::getCity;
                    case "pending" -> CityCount::getPending;
                    case "completed" -> CityCount::getCompleted;
                    case "total" -> CityCount::getTotal;
                    default -> null;
                  });
    }
    int total = list.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          list = list.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByCity " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(list);
  }

  @GetMapping("/api/audits/byClient")
  public ResponseEntity<List<ClientCount>> getAuditsByClient(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);
    List<ClientCount> clients = svc.getAuditsByClient(sorting, dateRange, targetPmEmail);
    Boolean isOyoFilter = parseIsOyoFilter(filter, null);
    if (isOyoFilter != null) {
      clients = clients.stream().filter(c -> {
        boolean isOyoClient = c.getClient() != null && "oyo".equalsIgnoreCase(c.getClient().trim());
        return isOyoFilter ? isOyoClient : !isOyoClient;
      }).toList();
    }
    int total = clients.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          clients = clients.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByClient " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(clients);
  }

  @GetMapping("/api/audits/{id}")
  public ResponseEntity<AuditDetailResponse> getAuditDetails(@PathVariable Long id) {
    return svc.getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping("/api/audits/{id}/cancel")
  public ResponseEntity<Audit> cancelAudit(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> reqBody) {
    String reason =
        (reqBody != null && reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    Audit cancelled = svc.cancelAudit(id, reason);
    return ResponseEntity.ok(cancelled);
  }

  @PutMapping({"/api/audits/bulk-cancel", "/api/audits/cancel"})
  public ResponseEntity<List<Audit>> cancelAuditsBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new java.util.ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    String reason =
        (reqBody.containsKey("reason") && reqBody.get("reason") != null)
            ? reqBody.get("reason").toString()
            : null;
    return ResponseEntity.ok(svc.cancelAuditsBulk(auditIds, reason));
  }

  @DeleteMapping("/api/audits/{id}")
  public ResponseEntity<Map<String, Object>> deleteAudit(@PathVariable Long id) {
    svc.deleteAudit(id);
    return ResponseEntity.ok(Map.of("id", id));
  }

  @DeleteMapping({"/api/audits/bulk-delete", "/api/audits"})
  public ResponseEntity<List<Long>> deleteAuditsBulk(
      @RequestParam(required = false) String filter,
      @RequestBody(required = false) Map<String, Object> reqBody) {
    List<Long> ids = new java.util.ArrayList<>();
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode node = mapper.readTree(filter);
        if (node.has("id")) {
          ids.addAll(RaQueryParser.parseLongList(node.get("id")));
        }
      } catch (Exception ignored) {
      }
    }
    if (reqBody != null) {
      if (reqBody.containsKey("ids")) {
        ids.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
      }
      if (reqBody.containsKey("auditIds")) {
        ids.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
      }
    }
    ids = ids.stream().distinct().toList();
    svc.deleteAudits(ids);
    return ResponseEntity.ok(ids);
  }

  @PutMapping({
    "/api/audits/{id}/reset-to-pending",
    "/api/audits/{id}/reset-pending",
    "/api/audits/{id}/reset-to-unscheduled",
    "/api/audits/{id}/reset-unscheduled"
  })
  public ResponseEntity<Audit> resetToPending(@PathVariable Long id) {
    return ResponseEntity.ok(svc.resetToPending(id));
  }

  @PutMapping({
    "/api/audits/bulk-reset-to-pending",
    "/api/audits/bulk-reset-pending",
    "/api/audits/bulk-reset-to-unscheduled",
    "/api/audits/bulk-reset-unscheduled"
  })
  public ResponseEntity<List<Audit>> resetToPendingBulk(@RequestBody Map<String, Object> reqBody) {
    List<Long> auditIds = new java.util.ArrayList<>();
    if (reqBody.containsKey("auditIds")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("auditIds"))));
    }
    if (reqBody.containsKey("ids")) {
      auditIds.addAll(RaQueryParser.parseLongList(mapper.valueToTree(reqBody.get("ids"))));
    }
    auditIds = auditIds.stream().distinct().toList();
    return ResponseEntity.ok(svc.resetToPendingBulk(auditIds));
  }

  @PutMapping({"/api/audits/{id:[0-9]+}/assign", "/api/audits/{id:[0-9]+}"})
  public ResponseEntity<?> assignAuditors(
      @PathVariable Long id, @RequestBody Map<String, Object> reqBody) {
    if (Boolean.TRUE.equals(reqBody.get("unassign"))) {
      Audit unassigned = svc.unassignAudit(id);
      return ResponseEntity.ok(svc.toAuditResponse(unassigned));
    }

    if ((reqBody.containsKey("scheduledDate") || reqBody.containsKey("auditDate"))
        && !reqBody.containsKey("employeeIds")
        && !reqBody.containsKey("vendorId")
        && !reqBody.containsKey("vendorIds")
        && !reqBody.containsKey("variableIds")
        && !reqBody.containsKey("freelancerIds")) {
      Object dateVal = reqBody.containsKey("auditDate") ? reqBody.get("auditDate") : reqBody.get("scheduledDate");
      LocalDate date =
          (dateVal != null && !dateVal.toString().isBlank())
              ? LocalDate.parse(dateVal.toString())
              : null;
      String reason =
          reqBody.get("reason") != null ? reqBody.get("reason").toString().trim() : null;
      Audit scheduled = svc.setScheduledDate(id, date, reason);
      return ResponseEntity.ok(svc.toAuditResponse(scheduled));
    }

    AssignAuditorsRequest assignReq = mapper.convertValue(reqBody, AssignAuditorsRequest.class);
    List<Long> empIds = assignReq.employeeIds();
    List<Long> vendorIds = assignReq.getEffectiveVendorIds();
    List<Long> varIds = assignReq.variableIds();
    List<Long> freelancerIds = assignReq.freelancerIds();

    boolean hasAnyAssignee =
        (empIds != null && !empIds.isEmpty())
            || (vendorIds != null && !vendorIds.isEmpty())
            || (varIds != null && !varIds.isEmpty())
            || (freelancerIds != null && !freelancerIds.isEmpty());

    if (!hasAnyAssignee) {
      Audit unassigned = svc.unassignAudit(id);
      return ResponseEntity.ok(svc.toAuditResponse(unassigned));
    }

    Audit updated =
        svc.assignAuditors(
            id,
            empIds,
            vendorIds,
            varIds,
            freelancerIds,
            assignReq.getParsedTimeFrom(),
            assignReq.getParsedTimeTo());
    return ResponseEntity.ok(svc.toAuditResponse(updated));
  }

  @GetMapping(value = {"/api/audits/{id}/selfies/{selfieId}/file", "/api/audits/{id}/selfies/{selfieId}/image"})
  public ResponseEntity<byte[]> getSelfieFile(
      @PathVariable Long id,
      @PathVariable Long selfieId) {
    byte[] data = auditorService.getSelfieFile(id, selfieId);
    String contentType = auditorService.determineContentType(selfieId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
        .body(data);
  }

  @GetMapping(value = {"/api/audits/{id}/qc-media/{mediaId}/file", "/api/audits/{id}/qc-media/{mediaId}/stream"})
  public ResponseEntity<byte[]> getQcMediaFile(
      @PathVariable Long id,
      @PathVariable Long mediaId) {
    byte[] data = auditorService.getQcMediaFile(id, mediaId);
    String contentType = auditorService.determineQcMediaContentType(mediaId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
        .body(data);
  }

  @GetMapping({"/api/audits/{id}/variance-report", "/api/auditor/audits/{id}/variance-report"})
  public ResponseEntity<?> getVarianceReport(@PathVariable Long id) {
    String presigned = auditorService.getVarianceReportPresignedUrl(id);
    if (presigned != null && !presigned.isBlank()) {
      return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(presigned)).build();
    }
    byte[] data = auditorService.getVarianceReportFile(id);
    Audit audit = svc.findById(id).orElse(null);
    String rawUrl =
        (audit != null && audit.getCompleted() != null)
            ? audit.getCompleted().getVarianceReportUrl()
            : null;
    String contentType = determineDocumentContentType(rawUrl, data);
    String filename = extractFilename(rawUrl, "variance-report.xlsx");
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  @PostMapping(value = {"/api/audits/{id}/variance-report", "/api/auditor/audits/{id}/variance-report"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AuditDetailResponse> uploadVarianceReport(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam(value = "file", required = false) MultipartFile fileParam,
      @RequestPart(value = "file", required = false) MultipartFile filePart) throws IOException {
    MultipartFile file = fileParam != null ? fileParam : filePart;
    String email = authentication != null ? authentication.getName() : null;
    return ResponseEntity.ok(svc.uploadVarianceReport(id, file, email));
  }

  @GetMapping({"/api/audits/{id}/sign-off-copy", "/api/auditor/audits/{id}/sign-off-copy"})
  public ResponseEntity<?> getSignOffCopy(@PathVariable Long id) {
    String presigned = auditorService.getSignOffCopyPresignedUrl(id);
    if (presigned != null && !presigned.isBlank()) {
      return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(presigned)).build();
    }
    byte[] data = auditorService.getSignOffCopyFile(id);
    Audit audit = svc.findById(id).orElse(null);
    String rawUrl =
        (audit != null && audit.getCompleted() != null)
            ? audit.getCompleted().getSignOffCopyUrl()
            : null;
    String contentType = determineDocumentContentType(rawUrl, data);
    String filename = extractFilename(rawUrl, "sign-off-copy");
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  @PostMapping(value = {"/api/audits/{id}/sign-off-copy", "/api/auditor/audits/{id}/sign-off-copy"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AuditDetailResponse> uploadSignOffCopy(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam(value = "file", required = false) MultipartFile fileParam,
      @RequestPart(value = "file", required = false) MultipartFile filePart) throws IOException {
    MultipartFile file = fileParam != null ? fileParam : filePart;
    String email = authentication != null ? authentication.getName() : null;
    return ResponseEntity.ok(svc.uploadSignOffCopy(id, file, email));
  }

  @GetMapping("/api/audits/{id}/selfies")
  public ResponseEntity<AuditSelfiesResponse> getAuditSelfies(
      Authentication authentication, @PathVariable Long id) {
    String email = authentication != null ? authentication.getName() : null;
    return ResponseEntity.ok(auditorService.getSelfies(email, id));
  }

  @GetMapping("/api/audits/{id}/qc-media")
  public ResponseEntity<AuditQcMediaResponse> getAuditQcMedia(
      Authentication authentication, @PathVariable Long id) {
    String email = authentication != null ? authentication.getName() : null;
    return ResponseEntity.ok(auditorService.getQcMedia(email, id));
  }

  private String determineDocumentContentType(String url, byte[] data) {
    if (url != null) {
      String lower = url.toLowerCase();
      if (lower.endsWith(".xlsx")) {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
      if (lower.endsWith(".xls")) {
        return "application/vnd.ms-excel";
      }
      if (lower.endsWith(".pdf")) {
        return "application/pdf";
      }
      if (lower.endsWith(".png")) {
        return "image/png";
      }
      if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
        return "image/jpeg";
      }
      if (lower.endsWith(".webp")) {
        return "image/webp";
      }
    }
    if (data != null && data.length >= 4) {
      if ((data[0] & 0xFF) == 0x50 && data[1] == 0x4B) {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
      if ((data[0] & 0xFF) == 0x25 && data[1] == 0x50 && data[2] == 0x44 && data[3] == 0x46) {
        return "application/pdf";
      }
      if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
        return "image/jpeg";
      }
      if ((data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
        return "image/png";
      }
    }
    return "application/octet-stream";
  }

  private String extractFilename(String url, String fallbackBase) {
    if (url != null && !url.isBlank()) {
      int slashIdx = url.lastIndexOf('/');
      if (slashIdx != -1 && slashIdx < url.length() - 1) {
        String name = url.substring(slashIdx + 1);
        int qIdx = name.indexOf('?');
        if (qIdx != -1) {
          name = name.substring(0, qIdx);
        }
        return name;
      }
    }
    return fallbackBase;
  }

  @GetMapping("/api/audits/audits-template")
  public ResponseEntity<byte[]> getAuditsTemplate(
      @RequestParam(value = "isOyo", required = false) Boolean isOyo) throws IOException {
    boolean oyo = Boolean.TRUE.equals(isOyo) || (isOyo == null && SecurityUtils.isCurrentUserOyoPm());
    byte[] templateBytes = svc.getAuditsTemplate(oyo);
    String filename = oyo ? "oyo_audits_template.xlsx" : "audits_template.xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(templateBytes);
  }

  @PostMapping(value = "/api/audits/validate-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public AuditsValidationResponse validateImport(
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFile,
      @RequestParam(value = "file", required = false) MultipartFile fileFallback,
      @RequestParam(value = "cityOverrides", required = false) String cityOverridesJson,
      @RequestParam(value = "auditorOverrides", required = false) String auditorOverridesJson) {
    MultipartFile file = auditsFile != null ? auditsFile : fileFallback;
    Map<Integer, String> cityOverrides = parseOverrides(cityOverridesJson);
    Map<Integer, String> auditorOverrides = parseOverrides(auditorOverridesJson);
    return svc.validateAuditsFile(file, null, null, null, null, cityOverrides, auditorOverrides);
  }

  @PostMapping(value = "/api/audits/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<?> importAudits(
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFile,
      @RequestParam(value = "file", required = false) MultipartFile fileFallback,
      @RequestParam(value = "cityOverrides", required = false) String cityOverridesJson,
      @RequestParam(value = "auditorOverrides", required = false) String auditorOverridesJson,
      MultipartHttpServletRequest request)
      throws IOException {
    MultipartFile file = auditsFile != null ? auditsFile : fileFallback;
    Map<Integer, String> cityOverrides = parseOverrides(cityOverridesJson);
    Map<Integer, String> auditorOverrides = parseOverrides(auditorOverridesJson);
    Map<String, MultipartFile> piDocFiles = new HashMap<>();
    MultipartFile commonDoc = null;
    for (Map.Entry<String, MultipartFile> entry : request.getFileMap().entrySet()) {
      String key = entry.getKey();
      if (key.equalsIgnoreCase("commonPiDoc") || key.equalsIgnoreCase("commonPiDocument") || key.equalsIgnoreCase("commonPiFile")) {
        commonDoc = entry.getValue();
      } else if (key.startsWith("piDoc_") || key.startsWith("piDocument_") || key.startsWith("piFile_")) {
        String rawPiNum = key.replaceFirst("^pi(Doc|Document|File)_", "");
        String normalized = ProformaService.normalizeInvoiceNumber(rawPiNum);
        if (!normalized.isEmpty()) {
          piDocFiles.put(normalized, entry.getValue());
        }
      }
    }
    Map<String, Object> result = svc.importAudits(file, piDocFiles, cityOverrides, auditorOverrides, commonDoc);
    return ResponseEntity.ok(result);
  }

  private static Map<Integer, String> parseOverrides(String json) {
    if (json == null || json.isBlank()) {
      return Collections.emptyMap();
    }
    try {
      Map<?, ?> raw = mapper.readValue(json, Map.class);
      Map<Integer, String> parsed = new HashMap<>();
      for (Map.Entry<?, ?> entry : raw.entrySet()) {
        try {
          int rowNum = Integer.parseInt(String.valueOf(entry.getKey()));
          if (entry.getValue() != null) {
            parsed.put(rowNum, String.valueOf(entry.getValue()));
          }
        } catch (NumberFormatException ignored) {}
      }
      return parsed;
    } catch (Exception e) {
      return Collections.emptyMap();
    }
  }

  @GetMapping("/api/audits/export-update-template")
  public ResponseEntity<byte[]> exportUpdateTemplate(
      @RequestParam(value = "ids", required = false) List<Long> ids,
      @RequestParam(value = "isOyo", required = false) Boolean isOyo) throws IOException {
    boolean oyo = Boolean.TRUE.equals(isOyo) || (isOyo == null && SecurityUtils.isCurrentUserOyoPm());
    byte[] bytes = auditUpdateService.generateAuditsUpdateTemplate(ids, oyo);
    String filename = oyo ? "oyo_audits_update_template.xlsx" : "audits_update_template.xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(bytes);
  }

  @PostMapping(value = "/api/audits/validate-update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public AuditsValidationResponse validateUpdate(
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFile,
      @RequestParam(value = "file", required = false) MultipartFile fileFallback,
      @RequestParam(value = "cityOverrides", required = false) String cityOverridesJson,
      @RequestParam(value = "auditorOverrides", required = false) String auditorOverridesJson) {
    MultipartFile file = auditsFile != null ? auditsFile : fileFallback;
    Map<Integer, String> cityOverrides = parseOverrides(cityOverridesJson);
    Map<Integer, String> auditorOverrides = parseOverrides(auditorOverridesJson);
    return auditUpdateService.validateAuditsUpdateFile(file, cityOverrides, auditorOverrides);
  }

  @PostMapping(value = "/api/audits/update-from-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<?> updateFromExcel(
      @RequestParam(value = "auditsFile", required = false) MultipartFile auditsFile,
      @RequestParam(value = "file", required = false) MultipartFile fileFallback,
      @RequestParam(value = "cityOverrides", required = false) String cityOverridesJson,
      @RequestParam(value = "auditorOverrides", required = false) String auditorOverridesJson) {
    MultipartFile file = auditsFile != null ? auditsFile : fileFallback;
    Map<Integer, String> cityOverrides = parseOverrides(cityOverridesJson);
    Map<Integer, String> auditorOverrides = parseOverrides(auditorOverridesJson);
    Map<String, Object> result =
        auditUpdateService.updateAuditsFromExcel(file, cityOverrides, auditorOverrides);
    return ResponseEntity.ok(result);
  }

  @PutMapping("/api/audits/{id:[0-9]+}/update-details")
  public ResponseEntity<?> updateAuditDetails(
      @PathVariable Long id, @RequestBody Map<String, Object> payload) {
    Map<String, Object> result = auditUpdateService.updateSingleAudit(id, payload);
    return ResponseEntity.ok(result);
  }

  @GetMapping("/api/audits/post-completion-changes")
  public ResponseEntity<List<AuditPostCompletionChange>> getPostCompletionChanges(
      @RequestParam(required = false, defaultValue = "[0,49]") String range,
      @RequestParam(required = false, defaultValue = "[\"id\",\"DESC\"]") String sort)
      throws Exception {
    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 49};
    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by(Sort.Order.desc("id"));
    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 50;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);
    Page<AuditPostCompletionChange> page = auditUpdateService.getPostCompletionChanges(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "audit-changes " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/assignment-removed")
  public ResponseEntity<List<Audit>> getAssignmentRemovedAudits(
      @RequestParam(required = false, defaultValue = "[0,49]") String range,
      @RequestParam(required = false, defaultValue = "[\"id\",\"DESC\"]") String sort)
      throws Exception {
    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 49};
    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by(Sort.Order.desc("id"));
    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 50;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);
    Page<Audit> page = auditUpdateService.getUnassignedAuditsForCurrentAuditor(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "audits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/reschedulings", "/api/audits/rescheduled", "/api/reschedulings"})
  public ResponseEntity<List<AuditReschedulingResponse>> getAllReschedulings(
      @RequestParam(required = false, defaultValue = "[0,49]") String range,
      @RequestParam(required = false, defaultValue = "[\"id\",\"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 49};
    String[] parsedSort =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort2(sort)
            : new String[] {"id", "DESC"};
    String sortField = parsedSort != null && parsedSort.length > 0 ? parsedSort[0] : "id";
    String sortDir = parsedSort != null && parsedSort.length > 1 ? parsedSort[1] : "DESC";

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 50;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Specification<AuditRescheduling> spec = (root, query, cb) -> cb.conjunction();

    if (SecurityUtils.isCurrentUserOyoPm()) {
      spec = spec.and(AuditReschedulingSpecifications.forOyoAudits());
    } else if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
      if (pmEmail != null) {
        spec = spec.and(AuditReschedulingSpecifications.forProjectManagerEmail(pmEmail));
      }
    }

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode node = mapper.readTree(filter);
      if (node.has("q") && !node.get("q").isNull() && !node.get("q").asText().isBlank()) {
        spec = spec.and(AuditReschedulingSpecifications.search(node.get("q").asText()));
      }
      if (node.has("clientId") && !node.get("clientId").isNull()) {
        spec = spec.and(AuditReschedulingSpecifications.forClient(node.get("clientId").asLong()));
      }
      if (node.has("cityId") && !node.get("cityId").isNull()) {
        spec = spec.and(AuditReschedulingSpecifications.forCity(node.get("cityId").asLong()));
      }
      if (node.has("brandId") && !node.get("brandId").isNull()) {
        spec = spec.and(AuditReschedulingSpecifications.forBrand(node.get("brandId").asLong()));
      }
      if (node.has("auditId") && !node.get("auditId").isNull()) {
        spec = spec.and(AuditReschedulingSpecifications.forAudit(node.get("auditId").asLong()));
      }
      if (node.has("pmId") && !node.get("pmId").isNull() && SecurityUtils.isCurrentUserBusinessHead()) {
        Long pmId = node.get("pmId").asLong();
        String targetPmEmail = resolveTargetPmEmail(filter, pmId);
        if (targetPmEmail != null) {
          spec = spec.and(AuditReschedulingSpecifications.forProjectManagerEmail(targetPmEmail));
        }
      }
      if (SecurityUtils.isCurrentUserBusinessHead()
          && node.has("isOyo")
          && !node.get("isOyo").isNull()) {
        spec =
            spec.and(
                node.get("isOyo").asBoolean()
                    ? AuditReschedulingSpecifications.forOyoAudits()
                    : AuditReschedulingSpecifications.forRetailAudits());
      }
      if (node.has("status") && !node.get("status").isNull()) {
        String status = node.get("status").asText().trim().toLowerCase();
        if ("pending".equals(status)) {
          spec = spec.and(AuditReschedulingSpecifications.forPendingAudits());
        }
      }
      DateRange dr = parseDateRangeFilter(filter);
      if (dr != null) {
        spec = spec.and(AuditReschedulingSpecifications.forScheduledDateBetween(dr));
      }
      Map<String, JsonNode> gridFilters = AgGridFilterSupport.parseGridFilters(node);
      if (!gridFilters.isEmpty()) {
        spec = spec.and(AuditReschedulingSpecifications.withGridFilters(gridFilters));
      }
    }

    spec = spec.and(AuditReschedulingSpecifications.withSort(sortField, sortDir));
    Page<AuditRescheduling> page = svc.getAuditReschedulings(spec, pageable);
    List<AuditReschedulingResponse> content =
        page.getContent().stream().map(AuditReschedulingResponse::from).toList();

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "reschedulings "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(content);
  }

  @GetMapping({"/api/audits/reschedulings/{id}", "/api/audits/rescheduled/{id}", "/api/reschedulings/{id}"})
  public ResponseEntity<AuditReschedulingResponse> getOneRescheduling(@PathVariable Long id) {
    return svc
        .getAuditReschedulingById(id)
        .map(AuditReschedulingResponse::from)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping("/api/audits/{id}/reschedulings")
  public ResponseEntity<List<AuditReschedulingResponse>> getAuditReschedulings(@PathVariable Long id) {
    List<AuditRescheduling> list = svc.getAuditReschedulingsByAuditId(id);
    List<AuditReschedulingResponse> responses =
        list.stream().map(AuditReschedulingResponse::from).toList();
    return ResponseEntity.ok(responses);
  }

  @PostMapping("/api/audits/{id}/reset-activity")
  public ResponseEntity<AuditDetailResponse> resetActivity(@PathVariable Long id) {
    AuditDetailResponse response = svc.resetActivity(id);
    return ResponseEntity.ok(response);
  }

  @RequestMapping(value = {"/api/audits/{id}/physical-stock", "/api/auditor/audits/{id}/physical-stock"}, method = {RequestMethod.POST, RequestMethod.PUT})
  public ResponseEntity<AuditDetailResponse> updatePhysicalStock(
      @PathVariable Long id, @RequestBody Map<String, Object> payload) {
    Integer qty = payload.get("physicalStockQty") != null ? ((Number) payload.get("physicalStockQty")).intValue() : null;
    Double val = payload.get("physicalStockValue") != null ? ((Number) payload.get("physicalStockValue")).doubleValue() : null;
    return ResponseEntity.ok(svc.updatePhysicalStock(id, qty, val));
  }

  @PutMapping("/api/audits/{id}/field-activity-notes")
  public ResponseEntity<AuditDetailResponse> updateFieldActivityNotes(
      @PathVariable Long id, @RequestBody Map<String, Object> payload) {
    String notes = payload != null && payload.get("notes") != null ? String.valueOf(payload.get("notes")) : null;
    return ResponseEntity.ok(svc.updateFieldActivityNotes(id, notes));
  }
}
