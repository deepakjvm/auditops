package com.adjectus.auditops.billing;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.billing.dto.ApproveBillingRequest;
import com.adjectus.auditops.billing.dto.AuditBillingListItem;
import com.adjectus.auditops.billing.dto.BillingRequestDto;
import com.adjectus.auditops.billing.dto.DisputeBillingRequest;
import com.adjectus.auditops.billing.dto.PmBillingAggregates;
import com.adjectus.auditops.billing.dto.PmCompletedBillingAggregates;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class PmBillingController {
  private final PmBillingService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public PmBillingController(PmBillingService svc) {
    this.svc = svc;
  }

  // --- BILLING RESOURCE (ALL STATUSES: PENDING, DISPUTED, NOT SUBMITTED, APPROVED) ---

  @GetMapping({"/api/billing", "/api/audits/billing"})
  public ResponseEntity<List<AuditBillingListItem>> getAuditorBilling(
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    CompletedFilters filters = parseFilters(filter);
    String status = (filters != null && filters.billingStatus() != null)
        ? filters.billingStatus()
        : "ALL";

    Sort sorting;
    if (sort != null && !sort.isBlank() && !sort.equals("[\"scheduledDate\", \"DESC\"]")) {
      sorting = RaQueryParser.parseSort(sort);
    } else if ("DISPUTED".equalsIgnoreCase(status)
        || "DISPUTED_SENT".equalsIgnoreCase(status)
        || "DISPUTED_RESPONDED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.lastInteractionAt\", \"DESC\"]");
    } else if ("NOT_SUBMITTED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"scheduledDate\", \"DESC\"]");
    } else if ("APPROVED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.approvedAt\", \"DESC\"]");
    } else if ("PENDING_APPROVAL".equalsIgnoreCase(status)
        || "PENDING_PM_REVIEW".equalsIgnoreCase(status)
        || "NOT_APPROVED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.submittedAt\", \"DESC\"]");
    } else {
      sorting = RaQueryParser.parseSort("[\"id\", \"DESC\"]");
    }

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditBillingListItem> page = svc.getAuditorBillingAudits(filters, status, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "billingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/billing/disputed", "/api/audits/billing/disputed"})
  public ResponseEntity<List<AuditBillingListItem>> getDisputedBilling(
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false, defaultValue = "[\"billingRequest.lastInteractionAt\", \"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    CompletedFilters filters = parseFilters(filter);
    Page<AuditBillingListItem> page = svc.getAuditorBillingAudits(filters, "DISPUTED", pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "disputedBillingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/billing/aggregates", "/api/audits/billing/aggregates"})
  public ResponseEntity<PmBillingAggregates> getAuditorBillingAggregates(
      @RequestParam(required = false) String filter) {
    CompletedFilters filters = parseFilters(filter);
    return ResponseEntity.ok(svc.getAuditorBillingAggregates(filters));
  }

  @GetMapping({"/api/billing/groupedByClient", "/api/audits/billing/groupedByClient"})
  public ResponseEntity<List<ClientListItem>> getBillingGroupedByClient(
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false, defaultValue = "[\"auditsCnt\", \"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    Pageable pageable = PageRequest.of((int) pageNumber, (int) pageSize);

    Map<String, String> filterMap = Map.of();
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filterMap = mapper.readValue(filter, new TypeReference<>() {});
      } catch (Exception ignored) {
      }
    }

    String q = filterMap.get("q");
    String billingStatus = filterMap.getOrDefault("billingStatus", "ALL");

    Page<ClientListItem> page = svc.getBillingGroupedByClient(billingStatus, q, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "clientsWithBillingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({
    "/api/billing/forClient",
    "/api/billing/forClient/{clientId}",
    "/api/audits/billing/forClient",
    "/api/audits/billing/forClient/{clientId}"
  })
  public ResponseEntity<List<AuditBillingListItem>> getBillingForClient(
      @PathVariable(required = false) Long clientId,
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    CompletedFilters filters = parseFilters(filter);
    Long targetClientId =
        clientId != null ? clientId : (filters != null ? filters.clientId() : null);

    String status = (filters != null && filters.billingStatus() != null)
        ? filters.billingStatus()
        : "ALL";

    Sort sorting;
    if (sort != null && !sort.isBlank() && !sort.equals("[\"scheduledDate\", \"DESC\"]")) {
      sorting = RaQueryParser.parseSort(sort);
    } else if ("DISPUTED".equalsIgnoreCase(status)
        || "DISPUTED_SENT".equalsIgnoreCase(status)
        || "DISPUTED_RESPONDED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.lastInteractionAt\", \"DESC\"]");
    } else if ("NOT_SUBMITTED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"scheduledDate\", \"DESC\"]");
    } else if ("APPROVED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.approvedAt\", \"DESC\"]");
    } else if ("PENDING_APPROVAL".equalsIgnoreCase(status)
        || "PENDING_PM_REVIEW".equalsIgnoreCase(status)
        || "NOT_APPROVED".equalsIgnoreCase(status)) {
      sorting = RaQueryParser.parseSort("[\"billingRequest.submittedAt\", \"DESC\"]");
    } else {
      sorting = RaQueryParser.parseSort("[\"id\", \"DESC\"]");
    }

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditBillingListItem> page =
        targetClientId != null
            ? svc.getBillingForClient(targetClientId, filters, status, pageable)
            : svc.getAuditorBillingAudits(filters, status, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "clientBillingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  // --- BILLING REQUEST DETAILS & ACTIONS (REVIEW / APPROVE / DISPUTE) ---

  @GetMapping({"/api/billing/{auditId}/request", "/api/audits/billing/{auditId}/request"})
  public ResponseEntity<BillingRequestDto> getBillingRequest(@PathVariable Long auditId) {
    return ResponseEntity.ok(svc.getBillingRequestForAudit(auditId));
  }

  @PostMapping({"/api/billing/{auditId}/approve", "/api/audits/billing/{auditId}/approve"})
  public ResponseEntity<BillingRequestDto> approveBilling(
      @PathVariable Long auditId,
      @RequestBody(required = false) ApproveBillingRequest request) {
    return ResponseEntity.ok(svc.approveBilling(auditId, request));
  }

  @PostMapping({"/api/billing/{auditId}/dispute", "/api/audits/billing/{auditId}/dispute"})
  public ResponseEntity<BillingRequestDto> disputeBilling(
      @PathVariable Long auditId,
      @RequestBody DisputeBillingRequest request) {
    return ResponseEntity.ok(svc.disputeBilling(auditId, request));
  }

  // --- COMPLETED BILLING RESOURCE (APPROVED CLAIMS) ---

  @GetMapping("/api/audits/completed-billing")
  public ResponseEntity<List<AuditBillingListItem>> getCompletedBilling(
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false, defaultValue = "[\"billingRequest.approvedAt\", \"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    CompletedFilters filters = parseFilters(filter);
    Page<AuditBillingListItem> page = svc.getCompletedBillingAudits(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "completedBillingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/audits/completed-billing/aggregates")
  public ResponseEntity<PmCompletedBillingAggregates> getCompletedBillingAggregates(
      @RequestParam(required = false) String filter) {
    CompletedFilters filters = parseFilters(filter);
    return ResponseEntity.ok(svc.getCompletedBillingAggregates(filters));
  }

  @GetMapping("/api/audits/completed-billing/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getCompletedBillingGroupedByClient(
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false, defaultValue = "[\"auditsCnt\", \"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    long pageSize = rangeValues[1] - rangeValues[0] + 1;
    long pageNumber = rangeValues[0] / pageSize;
    Pageable pageable = PageRequest.of((int) pageNumber, (int) pageSize);

    Map<String, String> filterMap = Map.of();
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        filterMap = mapper.readValue(filter, new TypeReference<>() {});
      } catch (Exception ignored) {
      }
    }

    String q = filterMap.get("q");
    Page<ClientListItem> page = svc.getBillingGroupedByClient("APPROVED", q, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "clientsWithCompletedBilling " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/api/audits/completed-billing/forClient", "/api/audits/completed-billing/forClient/{clientId}"})
  public ResponseEntity<List<AuditBillingListItem>> getCompletedBillingForClient(
      @PathVariable(required = false) Long clientId,
      @RequestParam(required = false, defaultValue = "[0, 24]") String range,
      @RequestParam(required = false, defaultValue = "[\"billingRequest.approvedAt\", \"DESC\"]") String sort,
      @RequestParam(required = false, defaultValue = "{}") String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    CompletedFilters filters = parseFilters(filter);
    Long targetClientId =
        clientId != null ? clientId : (filters != null ? filters.clientId() : null);

    Page<AuditBillingListItem> page =
        targetClientId != null
            ? svc.getCompletedBillingForClient(targetClientId, filters, pageable)
            : svc.getCompletedBillingAudits(filters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long end = page.getNumberOfElements() > 0
        ? (rangeValues[0] + page.getNumberOfElements() - 1)
        : rangeValues[0];
    headers.add(
        "Content-Range",
        "clientCompletedBillingAudits " + rangeValues[0] + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  private CompletedFilters parseFilters(String filter) {
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        return mapper.readValue(filter, CompletedFilters.class);
      } catch (Exception ignored) {
      }
    }
    return null;
  }
}
