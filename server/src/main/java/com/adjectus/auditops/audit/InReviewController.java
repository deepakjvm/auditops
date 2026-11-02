package com.adjectus.auditops.audit;

import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class InReviewController {
  private final InReviewService svc;
  private final AuditService auditService;
  private static final ObjectMapper mapper = new ObjectMapper();

  public InReviewController(InReviewService inReviewService, AuditService auditService) {
    this.svc = inReviewService;
    this.auditService = auditService;
  }

  @GetMapping("/api/audits/in-review")
  public ResponseEntity<List<AuditWithAuditors>> getAll(
      @RequestParam(required = false, defaultValue = "[0,24]") String range,
      @RequestParam(required = false, defaultValue = "[\"scheduledDate\",\"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    CompletedFilters filters = mapper.readValue(filter, CompletedFilters.class);
    Page<AuditWithAuditors> page = svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end =
        page.getNumberOfElements() > 0
            ? (rangeValues[0] + page.getNumberOfElements() - 1)
            : rangeValues[0];
    headers.add(
        "Content-Range",
        "inReviewAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/in-review/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getAllGroupedByClient(
      @RequestParam(required = false, defaultValue = "[0,24]") String range,
      @RequestParam(required = false, defaultValue = "[\"id\",\"ASC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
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
    long end =
        page.getNumberOfElements() > 0
            ? (rangeValues[0] + page.getNumberOfElements() - 1)
            : rangeValues[0];
    headers.add(
        "Content-Range",
        "clientsWithInReviewAudits "
            + rangeValues[0]
            + "-"
            + end
            + "/"
            + page.getTotalElements());
    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private Sort getSorting(String sort, Map<String, String> fieldMap) {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    String field = fieldMap.getOrDefault(parsedSort[0], parsedSort[0]);
    return parsedSort[1].equals("ASC") ? Sort.by(field).ascending() : Sort.by(field).descending();
  }

  private Pageable getPageable(long[] rangeValues, Sort sorting) {
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    if (pageSize <= 0) pageSize = 25;
    long pageNumber = rangeValues[0] / pageSize;
    return PageRequest.of((int) pageNumber, (int) pageSize, sorting);
  }

  @GetMapping({"/api/audits/in-review/forClient", "/api/audits/in-review/forClient/{clientId}"})
  public ResponseEntity<List<AuditWithAuditors>> getForClient(
      @PathVariable(required = false) Long clientId,
      @RequestParam(required = false, defaultValue = "[0,24]") String range,
      @RequestParam(required = false, defaultValue = "[\"scheduledDate\",\"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    String[] parsedSort = RaQueryParser.parseSort2(sort);
    Sort sorting =
        parsedSort[1].equals("ASC")
            ? Sort.by(parsedSort[0]).ascending()
            : Sort.by(parsedSort[0]).descending();

    long[] rangeValues = RaQueryParser.parseRange(range);
    Pageable pageable = getPageable(rangeValues, sorting);

    CompletedFilters filters = mapper.readValue(filter, CompletedFilters.class);
    Long targetClientId =
        clientId != null ? clientId : (filters != null ? filters.clientId() : null);
    Page<AuditWithAuditors> page =
        targetClientId != null
            ? svc.getForClient(targetClientId, filters, pageable)
            : svc.getAll(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end =
        page.getNumberOfElements() > 0
            ? (rangeValues[0] + page.getNumberOfElements() - 1)
            : rangeValues[0];
    headers.add(
        "Content-Range",
        "inReviewAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/in-review/count")
  public Long getInReviewCount(
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId) {
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        CompletedFilters filters = mapper.readValue(filter, CompletedFilters.class);
        if (pmId != null && filters.pmId() == null) {
          filters =
              new CompletedFilters(
                  filters.clientId(),
                  filters.q(),
                  filters.cityId(),
                  filters.scheduledDateRange(),
                  filters.vendorId(),
                  filters.employeeId(),
                  filters.variableId(),
                  filters.brandId(),
                  filters.dateRange(),
                  filters.billingStatus(),
                  pmId);
        }
        return svc.getAggregates(filters).auditsCount();
      } catch (Exception ignored) {
      }
    }
    return svc.getInReviewCount(pmId);
  }

  @GetMapping({"/api/audits/in-review/aggregates", "/api/audits/in-review/summary"})
  public ResponseEntity<AuditSummaryResponse> getAggregates(
      @RequestParam(required = false) String filter) {
    CompletedFilters filters = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filters = mapper.readValue(filter, CompletedFilters.class);
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(svc.getAggregates(filters));
  }

  @GetMapping("/api/audits/in-review/{id}")
  public ResponseEntity<AuditDetailResponse> getOne(@PathVariable Long id) {
    return auditService
        .getAuditDetails(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping({"/api/audits/in-review/{id}/approve", "/api/audits/{id}/approve"})
  public ResponseEntity<AuditDetailResponse> approveAudit(
      Authentication authentication,
      @PathVariable Long id) {
    String approverEmail = authentication != null ? authentication.getName() : null;
    return ResponseEntity.ok(svc.approveAudit(id, approverEmail));
  }

  public record RejectAuditRequest(
      String rejectionReason,
      String reason,
      String notes) {
    public String effectiveReason() {
      if (rejectionReason != null && !rejectionReason.isBlank()) return rejectionReason.trim();
      if (reason != null && !reason.isBlank()) return reason.trim();
      if (notes != null && !notes.isBlank()) return notes.trim();
      return null;
    }
  }

  @PostMapping({"/api/audits/in-review/{id}/reject", "/api/audits/{id}/reject"})
  public ResponseEntity<AuditDetailResponse> rejectAudit(
      Authentication authentication,
      @PathVariable Long id,
      @RequestBody(required = false) RejectAuditRequest request) {
    String rejectorEmail = authentication != null ? authentication.getName() : null;
    String reason = request != null ? request.effectiveReason() : null;
    return ResponseEntity.ok(svc.rejectAudit(id, reason, rejectorEmail));
  }
}
