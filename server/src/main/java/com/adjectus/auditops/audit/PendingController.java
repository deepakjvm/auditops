package com.adjectus.auditops.audit;

import jakarta.validation.Valid;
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
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.PendingFilters;
import com.adjectus.auditops.audit.dto.PendingRequest;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class PendingController {
  private final PendingService svc;
  private final AuditService auditService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public PendingController(PendingService pendingService, AuditService auditService) {
    this.svc = pendingService;
    this.auditService = auditService;
  }

  @GetMapping({"/api/audits/pending", "/api/audits/unscheduled"})
  public ResponseEntity<List<Audit>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    PendingFilters filters = mapper.readValue(filter, PendingFilters.class);
    Page<Audit> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "pendingAudits "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/pending/groupedByClient", "/api/audits/unscheduled/groupedByClient"})
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    Map<String, String> fieldMap =
        Map.of(
            "id",
            "a.store.brand.client.id",
            "clientName",
            "a.store.brand.client.name",
            "auditsCnt",
            "Count(*)",
            "totalAmount",
            "Sum(a.proforma.amount))");
    Sort sorting = getSorting(sort, fieldMap);

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    Map<String, String> filterMap = mapper.readValue(filter, new TypeReference<>() {});
    Page<ClientListItem> page = svc.getClientLi(filterMap.get("q"), pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "clientsWithPendingAudits "
            + rangeValues[0]
            + "-"
            + page.getNumberOfElements()
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    return parsedSort[1].equals("ASC")
        ? Sort.by(fieldMap.get(parsedSort[0])).ascending()
        : Sort.by(fieldMap.get(parsedSort[0])).descending();
  }

  @GetMapping({
    "/api/audits/pending/forClient",
    "/api/audits/pending/forClient/{clientId}",
    "/api/audits/unscheduled/forClient",
    "/api/audits/unscheduled/forClient/{clientId}"
  })
  public ResponseEntity<List<Audit>> getForClient(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    return getAll(range, sort, filter);
  }

  @GetMapping({"/api/audits/pending/{id}", "/api/audits/unscheduled/{id}"})
  public ResponseEntity<AuditDetailResponse> getOne(@PathVariable long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PutMapping({"/api/audits/pending/{id}", "/api/audits/unscheduled/{id}"})
  public Audit setScheduledDate(
      @PathVariable long id, @Valid @RequestBody PendingRequest reqBody) {
    return svc.setScheduledDate(id, reqBody.scheduledDate(), reqBody.reason());
  }

  @GetMapping({"/api/audits/pending/count", "/api/audits/unscheduled/count"})
  public Long getPendingCount(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) Boolean isOyo) {
    Boolean filterIsOyo = isOyo;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        PendingFilters filters = mapper.readValue(filter, PendingFilters.class);
        if (filterIsOyo == null && filters.isOyo() != null) {
          filterIsOyo = filters.isOyo();
        }
        if ((pmId != null && filters.pmId() == null) || (filterIsOyo != null && filters.isOyo() == null)) {
          filters =
              new PendingFilters(
                  filters.clientId(),
                  filters.q(),
                  filters.cityId(),
                  filters.brandId(),
                  filters.createdDateRange(),
                  filters.dateRange(),
                  pmId != null ? pmId : filters.pmId(),
                  filterIsOyo);
        }
        return svc.getAggregates(filters).auditsCount();
      } catch (Exception ignored) {
      }
    }
    return svc.getPendingCount(pmId, filterIsOyo);
  }

  @GetMapping({
    "/api/audits/pending/aggregates",
    "/api/audits/pending/summary",
    "/api/audits/unscheduled/aggregates",
    "/api/audits/unscheduled/summary"
  })
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    PendingFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, PendingFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @GetMapping({"/api/audits/pending/for7Days", "/api/audits/unscheduled/for7Days"})
  public Long getPendingFor7Days(
      @RequestParam(required = false) Long pmId,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean isOyo) {
    Long targetPmId = pmId;
    Boolean targetIsOyo = isOyo;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        PendingFilters filters = mapper.readValue(filter, PendingFilters.class);
        if (targetPmId == null) {
          targetPmId = filters.pmId();
        }
        if (targetIsOyo == null) {
          targetIsOyo = filters.isOyo();
        }
      } catch (Exception ignored) {
      }
    }
    return svc.getPendingFor7Days(targetPmId, targetIsOyo);
  }
}
