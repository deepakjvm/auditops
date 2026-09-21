package com.adjectus.silver.controller;

import com.adjectus.silver.dto.auditor.AuditorAuditItem;
import com.adjectus.silver.dto.auditor.AuditorCompleteRequest;
import com.adjectus.silver.dto.auditor.AuditorCompletedAggregates;
import com.adjectus.silver.dto.auditor.AuditorProfileResponse;
import com.adjectus.silver.dto.auditor.AuditorUpcomingAggregates;
import com.adjectus.silver.dto.filter.DateRange;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.service.AuditorService;
import com.adjectus.silver.util.RaQueryParser;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/auditor")
@RequiredArgsConstructor
public class AuditorController {

  private final AuditorService auditorService;
  private static final ObjectMapper mapper = new ObjectMapper();

  @GetMapping("/profile")
  public ResponseEntity<AuditorProfileResponse> getProfile(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getProfile(email));
  }

  @GetMapping("/next7DaysCount")
  public ResponseEntity<Long> getNext7DaysCount(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getNext7DaysCount(email));
  }

  @GetMapping("/audits")
  public ResponseEntity<List<AuditorAuditItem>> getAudits(
      Authentication authentication,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String q)
      throws Exception {

    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();

    String parsedStatus = status;
    String parsedQ = q;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("status")) {
          parsedStatus = root.get("status").asText(null);
        }
        if (root.has("q")) {
          parsedQ = root.get("q").asText(null);
        }
      } catch (Exception ignored) {
      }
    }

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("scheduledDate").descending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getAudits(email, parsedStatus, parsedQ, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "auditorAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/audits/{id}")
  public ResponseEntity<AuditorAuditItem> getAuditById(
      Authentication authentication, @PathVariable Long id) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getAuditById(email, id));
  }

  @PostMapping("/audits/{id}/complete")
  public ResponseEntity<AuditorAuditItem> completeAudit(
      Authentication authentication,
      @PathVariable Long id,
      @Valid @RequestBody AuditorCompleteRequest request) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.completeAudit(email, id, request));
  }

  // --- UPCOMING AUDITS RESOURCE ---

  @GetMapping("/upcoming")
  public ResponseEntity<List<AuditorAuditItem>> getUpcomingAudits(
      Authentication authentication,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "scheduledDate", false);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getUpcomingAudits(
            email,
            fp.clientId(),
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            fp.status(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "upcomingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/upcoming/aggregates")
  public ResponseEntity<AuditorUpcomingAggregates> getUpcomingAggregates(
      Authentication authentication, @RequestParam(required = false) String filter) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    return ResponseEntity.ok(
        auditorService.getUpcomingAggregates(
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange()));
  }

  @GetMapping("/upcoming/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getUpcomingGroupedByClient(
      Authentication authentication,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page =
        auditorService.getUpcomingGroupedByClient(email, fp.q(), pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientsWithUpcomingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/upcoming/forClient", "/upcoming/forClient/{clientId}"})
  public ResponseEntity<List<AuditorAuditItem>> getUpcomingForClient(
      Authentication authentication,
      @PathVariable(required = false) Long clientId,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    Long targetClientId = clientId != null ? clientId : fp.clientId();

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "scheduledDate", false);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getUpcomingAudits(
            email,
            targetClientId,
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            fp.status(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientUpcomingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/upcoming/{id}")
  public ResponseEntity<AuditorAuditItem> getUpcomingAuditById(
      Authentication authentication, @PathVariable Long id) {
    return getAuditById(authentication, id);
  }

  // --- COMPLETED AUDITS RESOURCE ---

  @GetMapping("/completed")
  public ResponseEntity<List<AuditorAuditItem>> getCompletedAudits(
      Authentication authentication,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "scheduledDate", true);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getCompletedAudits(
            email,
            fp.clientId(),
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "completedAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/completed/aggregates")
  public ResponseEntity<AuditorCompletedAggregates> getCompletedAggregates(
      Authentication authentication, @RequestParam(required = false) String filter) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    return ResponseEntity.ok(
        auditorService.getCompletedAggregates(
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange()));
  }

  @GetMapping("/completed/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getCompletedGroupedByClient(
      Authentication authentication,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page =
        auditorService.getCompletedGroupedByClient(email, fp.q(), pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientsWithCompletedAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/completed/forClient", "/completed/forClient/{clientId}"})
  public ResponseEntity<List<AuditorAuditItem>> getCompletedForClient(
      Authentication authentication,
      @PathVariable(required = false) Long clientId,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    Long targetClientId = clientId != null ? clientId : fp.clientId();

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "scheduledDate", true);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getCompletedAudits(
            email,
            targetClientId,
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end =
        page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientCompletedAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/completed/{id}")
  public ResponseEntity<AuditorAuditItem> getCompletedAuditById(
      Authentication authentication, @PathVariable Long id) {
    return getAuditById(authentication, id);
  }

  private Sort parseSafeSort(String sort, String defaultField, boolean desc) {
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        Sort s = RaQueryParser.parseSort(sort);
        for (Sort.Order order : s) {
          String prop = order.getProperty();
          if (prop.equals("id") || prop.equals("scheduledDate") || prop.equals("stockQty") || prop.equals("stockValue")) {
            return s;
          }
        }
      } catch (Exception ignored) {
      }
    }
    return desc ? Sort.by(defaultField).descending() : Sort.by(defaultField).ascending();
  }

  private FilterParams parseFilter(String filter) {
    Long cityId = null;
    Long clientId = null;
    Long brandId = null;
    String q = null;
    String status = null;
    DateRange dateRange = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode root = mapper.readTree(filter);
        if (root.has("q") && !root.get("q").isNull()) {
          q = root.get("q").asText(null);
        }
        if (root.has("cityId") && !root.get("cityId").isNull()) {
          cityId = root.get("cityId").asLong();
        }
        if (root.has("clientId") && !root.get("clientId").isNull()) {
          clientId = root.get("clientId").asLong();
        }
        if (root.has("brandId") && !root.get("brandId").isNull()) {
          brandId = root.get("brandId").asLong();
        }
        if (root.has("status") && !root.get("status").isNull()) {
          status = root.get("status").asText(null);
        }
        if (root.has("scheduledDateRange") && !root.get("scheduledDateRange").isNull()) {
          dateRange = mapper.treeToValue(root.get("scheduledDateRange"), DateRange.class);
        } else if (root.has("completedDateRange") && !root.get("completedDateRange").isNull()) {
          dateRange = mapper.treeToValue(root.get("completedDateRange"), DateRange.class);
        } else if (root.has("dateRange") && !root.get("dateRange").isNull()) {
          dateRange = mapper.treeToValue(root.get("dateRange"), DateRange.class);
        }
      } catch (Exception ignored) {
      }
    }
    return new FilterParams(cityId, clientId, brandId, q, status, dateRange);
  }

  private record FilterParams(
      Long cityId,
      Long clientId,
      Long brandId,
      String q,
      String status,
      DateRange dateRange) {}
}
