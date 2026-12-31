package com.adjectus.auditops.audit;

import jakarta.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.dto.AuditQcMediaDto;
import com.adjectus.auditops.audit.dto.AuditQcMediaResponse;
import com.adjectus.auditops.audit.dto.AuditSelfiesResponse;
import com.adjectus.auditops.audit.dto.AuditorAuditItem;
import com.adjectus.auditops.audit.dto.AuditorCompleteRequest;
import com.adjectus.auditops.audit.dto.AuditorCompletedAggregates;
import com.adjectus.auditops.audit.dto.AuditorRunningAggregates;
import com.adjectus.auditops.audit.dto.AuditorProfileResponse;
import com.adjectus.auditops.audit.dto.AuditorUpcomingAggregates;
import com.adjectus.auditops.billing.dto.BillingRequestDto;
import com.adjectus.auditops.billing.dto.CreateDraftBillingRequest;
import com.adjectus.auditops.billing.dto.SubmitBillingRequest;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.storage.StorageService;

@RestController
@RequestMapping("/api/auditor")
@RequiredArgsConstructor
public class AuditorController {

  private final AuditorService auditorService;
  private final StorageService storageService;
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("auditDate").descending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page = auditorService.getAudits(email, parsedStatus, parsedQ, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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

  @PostMapping(value = "/audits/{id}/complete", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AuditorAuditItem> completeAuditMultipart(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam(value = "stockQty", required = false) Integer stockQty,
      @RequestParam(value = "stockValue", required = false) Integer stockValue,
      @RequestParam(value = "physicalStockQty", required = false) Integer physicalStockQty,
      @RequestParam(value = "physicalStockValue", required = false) Double physicalStockValue,
      @RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date,
      @RequestParam(value = "notes", required = false) String notes,
      @RequestPart(value = "signOffCopy", required = false) MultipartFile signOffCopy,
      @RequestPart(value = "sign_off_copy", required = false) MultipartFile signOffCopyAlt,
      @RequestPart(value = "varianceReport", required = false) MultipartFile varianceReport,
      @RequestPart(value = "variance_report", required = false) MultipartFile varianceReportAlt,
      @RequestPart(value = "file", required = false) MultipartFile fileAlt)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    MultipartFile signOffFile =
        signOffCopy != null ? signOffCopy : (signOffCopyAlt != null ? signOffCopyAlt : fileAlt);
    MultipartFile varianceFile = varianceReport != null ? varianceReport : varianceReportAlt;
    AuditorCompleteRequest request = new AuditorCompleteRequest(date, notes, physicalStockQty, physicalStockValue);
    return ResponseEntity.ok(
        auditorService.completeAudit(email, id, request, signOffFile, varianceFile));
  }

  @RequestMapping(value = "/audits/{id}/physical-stock", method = {RequestMethod.POST, RequestMethod.PUT}, consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<AuditorAuditItem> updatePhysicalStock(
      Authentication authentication,
      @PathVariable Long id,
      @RequestBody Map<String, Object> payload) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    Integer qty = payload.get("physicalStockQty") != null ? ((Number) payload.get("physicalStockQty")).intValue() : null;
    Double val = payload.get("physicalStockValue") != null ? ((Number) payload.get("physicalStockValue")).doubleValue() : null;
    return ResponseEntity.ok(auditorService.updatePhysicalStock(email, id, qty, val));
  }

  @PostMapping(value = "/audits/{id}/complete", consumes = MediaType.APPLICATION_JSON_VALUE)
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

  @GetMapping("/audits/{id}/selfies")
  public ResponseEntity<AuditSelfiesResponse> getSelfies(
      Authentication authentication, @PathVariable Long id) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getSelfies(email, id));
  }

  @PostMapping(value = "/audits/{id}/selfies", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<Map<String, Object>> uploadSelfieMultipart(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam("type") String type,
      @RequestPart("file") MultipartFile file) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.uploadSelfie(email, id, type, file));
  }

  @DeleteMapping("/audits/{id}/selfies/{selfieId}")
  public ResponseEntity<Void> deleteSelfie(
      Authentication authentication,
      @PathVariable Long id,
      @PathVariable Long selfieId) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    auditorService.deleteSelfie(email, id, selfieId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping(value = {"/audits/{id}/selfies/{selfieId}/file", "/audits/{id}/selfies/{selfieId}/image"})
  public ResponseEntity<byte[]> getSelfieFile(
      @PathVariable Long id,
      @PathVariable Long selfieId) {
    byte[] data = auditorService.getSelfieFile(id, selfieId);
    String contentType = auditorService.determineContentType(selfieId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  @GetMapping("/audits/{id}/qc-media")
  public ResponseEntity<AuditQcMediaResponse> getQcMedia(
      Authentication authentication, @PathVariable Long id) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getQcMedia(email, id));
  }

  @PostMapping(value = "/audits/{id}/qc-media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AuditQcMediaDto> uploadQcMedia(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam(value = "mediaType", required = false) String mediaType,
      @RequestParam(value = "duration", required = false) Double duration,
      @RequestPart("file") MultipartFile file)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(
        auditorService.uploadQcMedia(email, id, mediaType, duration, file));
  }

  @DeleteMapping("/audits/{id}/qc-media/{mediaId}")
  public ResponseEntity<Void> deleteQcMedia(
      Authentication authentication,
      @PathVariable Long id,
      @PathVariable Long mediaId) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    auditorService.deleteQcMedia(email, id, mediaId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping(value = {"/audits/{id}/qc-media/{mediaId}/file", "/audits/{id}/qc-media/{mediaId}/stream"})
  public ResponseEntity<byte[]> getQcMediaFile(
      @PathVariable Long id,
      @PathVariable Long mediaId) {
    byte[] data = auditorService.getQcMediaFile(id, mediaId);
    String contentType = auditorService.determineQcMediaContentType(mediaId, data);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  @PostMapping(value = "/audits/{id}/selfie", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<Map<String, Object>> uploadSelfie(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam("type") String type,
      @RequestPart("file") MultipartFile file) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.uploadSelfie(email, id, type, file));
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", false);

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
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page = auditorService.getUpcomingGroupedByClient(email, fp.q(), pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", false);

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
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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

  // --- RUNNING AUDITS RESOURCE ---

  @GetMapping("/running")
  public ResponseEntity<List<AuditorAuditItem>> getRunningAudits(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", false);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getRunningAudits(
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
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "runningAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/running/aggregates")
  public ResponseEntity<AuditorRunningAggregates> getRunningAggregates(
      Authentication authentication, @RequestParam(required = false) String filter) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    return ResponseEntity.ok(
        auditorService.getRunningAggregates(
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange()));
  }

  @GetMapping("/running/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getRunningGroupedByClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page = auditorService.getRunningGroupedByClient(email, fp.q(), pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientsWithRunningAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/running/forClient", "/running/forClient/{clientId}"})
  public ResponseEntity<List<AuditorAuditItem>> getRunningForClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", false);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getRunningAudits(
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
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientRunningAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/running/{id}")
  public ResponseEntity<AuditorAuditItem> getRunningAuditById(
      Authentication authentication, @PathVariable Long id) {
    return getAuditById(authentication, id);
  }

  // --- IN-REVIEW AUDITS RESOURCE ---

  @GetMapping("/in-review")
  public ResponseEntity<List<AuditorAuditItem>> getInReviewAudits(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", true);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getInReviewAudits(
            email,
            fp.clientId(),
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "inReviewAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/in-review/aggregates")
  public ResponseEntity<AuditorCompletedAggregates> getInReviewAggregates(
      Authentication authentication, @RequestParam(required = false) String filter) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    return ResponseEntity.ok(
        auditorService.getInReviewAggregates(
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange()));
  }

  @GetMapping("/in-review/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getInReviewGroupedByClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page = auditorService.getInReviewGroupedByClient(email, fp.q(), pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientsWithInReviewAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/in-review/forClient", "/in-review/forClient/{clientId}"})
  public ResponseEntity<List<AuditorAuditItem>> getInReviewForClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", true);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<AuditorAuditItem> page =
        auditorService.getInReviewAudits(
            email,
            targetClientId,
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientInReviewAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/in-review/{id}")
  public ResponseEntity<AuditorAuditItem> getInReviewAuditById(
      Authentication authentication, @PathVariable Long id) {
    return getAuditById(authentication, id);
  }

  // --- BILLING RESOURCE ---

  @GetMapping("/billing")
  public ResponseEntity<List<AuditorAuditItem>> getBillingAudits(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    String billingStatus =
        (fp.billingStatus() != null && !fp.billingStatus().isBlank())
            ? fp.billingStatus()
            : "NOT_APPROVED";

    Sort sorting;
    if (sort != null && !sort.isBlank() && !sort.equals("[\"scheduledDate\", \"DESC\"]")) {
      sorting = parseSafeSort(sort, "auditDate", true);
    } else if ("DISPUTED".equalsIgnoreCase(billingStatus)
        || "DISPUTED_SENT".equalsIgnoreCase(billingStatus)
        || "DISPUTED_RESPONDED".equalsIgnoreCase(billingStatus)) {
      sorting = parseSafeSort(null, "billingRequest.lastInteractionAt", true);
    } else {
      sorting = parseSafeSort(sort, "auditDate", true);
    }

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
            billingStatus,
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "billingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/in-review-billing")
  public ResponseEntity<List<BillingRequestDto>> getInReviewBillingRequests(
      Authentication authentication,
      @RequestParam(required = false) String range)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);
    Page<BillingRequestDto> page = auditorService.getInReviewBillingRequests(email, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "inReviewBillingRequests " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/completed-billing")
  public ResponseEntity<List<BillingRequestDto>> getCompletedBillingRequests(
      Authentication authentication,
      @RequestParam(required = false) String range)
      throws Exception {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);
    Page<BillingRequestDto> page = auditorService.getCompletedBillingRequests(email, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "completedBillingRequests " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/billing/aggregates")
  public ResponseEntity<AuditorCompletedAggregates> getBillingAggregates(
      Authentication authentication, @RequestParam(required = false) String filter) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    FilterParams fp = parseFilter(filter);
    String billingStatus =
        (fp.billingStatus() != null && !fp.billingStatus().isBlank())
            ? fp.billingStatus()
            : "NOT_APPROVED";
    return ResponseEntity.ok(
        auditorService.getCompletedAggregates(
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange(), billingStatus));
  }

  @GetMapping("/billing/groupedByClient")
  public ResponseEntity<List<ClientListItem>> getBillingGroupedByClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page =
        auditorService.getCompletedGroupedByClient(email, fp.q(), "NOT_APPROVED", pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientsWithBillingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping({"/billing/forClient", "/billing/forClient/{clientId}"})
  public ResponseEntity<List<AuditorAuditItem>> getBillingForClient(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", true);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    String billingStatus =
        (fp.billingStatus() != null && !fp.billingStatus().isBlank())
            ? fp.billingStatus()
            : "NOT_APPROVED";

    Page<AuditorAuditItem> page =
        auditorService.getCompletedAudits(
            email,
            targetClientId,
            fp.cityId(),
            fp.brandId(),
            fp.q(),
            fp.dateRange(),
            billingStatus,
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range",
        "clientBillingAudits " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/billing/{id}")
  public ResponseEntity<AuditorAuditItem> getBillingAuditById(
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", true);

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
            "APPROVED",
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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
            email, fp.clientId(), fp.cityId(), fp.brandId(), fp.q(), fp.dateRange(), "APPROVED"));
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) limit = 25;

    Pageable pageable = PageRequest.of((int) (offset / limit), limit);

    Page<ClientListItem> page =
        auditorService.getCompletedGroupedByClient(email, fp.q(), "APPROVED", pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting = parseSafeSort(sort, "auditDate", true);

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
            "APPROVED",
            pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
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

  @PostMapping(value = "/billing/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<Map<String, String>> uploadBillingReceipt(
      Authentication authentication,
      @RequestPart("file") MultipartFile file)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    if (file == null || file.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
    }
    String url = storageService.upload(file, "billing-bills");
    return ResponseEntity.ok(
        Map.of(
            "url", url,
            "fileName", file.getOriginalFilename() != null ? file.getOriginalFilename() : "receipt"));
  }

  @PostMapping(value = {"/billing/draft"}, consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<BillingRequestDto> createDraftBilling(
      Authentication authentication, @RequestBody CreateDraftBillingRequest request)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(
        auditorService.createDraftBillingRequest(
            email, request.auditIds(), request.notes(), request.items()));
  }

  @GetMapping("/billing/requests/{billingId}")
  public ResponseEntity<BillingRequestDto> getBillingRequestById(
      Authentication authentication, @PathVariable Long billingId) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getBillingRequestById(email, billingId));
  }

  @PutMapping(
      value = "/billing/requests/{billingId}/draft",
      consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<BillingRequestDto> saveDraftBilling(
      Authentication authentication,
      @PathVariable Long billingId,
      @RequestBody SubmitBillingRequest request)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(
        auditorService.saveDraftBillingRequest(
            email, billingId, request.notes(), request.items()));
  }

  @PostMapping(
      value = "/billing/requests/{billingId}/submit",
      consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<BillingRequestDto> submitBillingById(
      Authentication authentication,
      @PathVariable Long billingId,
      @RequestBody SubmitBillingRequest request)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(
        auditorService.submitBillingRequestById(
            email, billingId, request.notes(), request.items()));
  }

  @DeleteMapping("/billing/requests/{billingId}")
  public ResponseEntity<Void> discardDraftBilling(
      Authentication authentication, @PathVariable Long billingId) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    auditorService.discardDraftBillingRequest(email, billingId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping({"/billing/{id}/request", "/completed/{id}/billing"})
  public ResponseEntity<BillingRequestDto> getBillingRequest(
      Authentication authentication, @PathVariable Long id) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    return ResponseEntity.ok(auditorService.getBillingRequest(email, id));
  }

  @PostMapping(
      value = {"/billing/{id}/request", "/billing/{id}"},
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<BillingRequestDto> submitBillingMultipart(
      Authentication authentication,
      @PathVariable Long id,
      @RequestParam(value = "notes", required = false) String notes,
      @RequestParam(value = "billingData", required = false) String billingDataJson,
      @RequestPart(value = "files", required = false) List<MultipartFile> files)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();

    List<SubmitBillingRequest.SubmitBillingItem> items = new java.util.ArrayList<>();
    String parsedNotes = notes;

    if (billingDataJson != null && !billingDataJson.isBlank()) {
      try {
        SubmitBillingRequest subReq =
            mapper.readValue(billingDataJson, SubmitBillingRequest.class);
        if (subReq.items() != null) items = subReq.items();
        if (subReq.notes() != null && parsedNotes == null) parsedNotes = subReq.notes();
      } catch (Exception ignored) {
      }
    }

    return ResponseEntity.ok(
        auditorService.submitBillingRequest(email, id, parsedNotes, items, files));
  }

  @PostMapping(
      value = {"/billing/{id}/request", "/billing/{id}"},
      consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<BillingRequestDto> submitBillingJson(
      Authentication authentication,
      @PathVariable Long id,
      @RequestBody SubmitBillingRequest request)
      throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    if (Boolean.TRUE.equals(request.noClaim())) {
      return ResponseEntity.ok(auditorService.submitNoClaim(email, id, request.notes()));
    }
    return ResponseEntity.ok(
        auditorService.submitBillingRequest(
            email, id, request.notes(), request.items(), null));
  }

  @PostMapping(value = {"/billing/{id}/no-claim"})
  public ResponseEntity<BillingRequestDto> submitNoClaim(
      Authentication authentication,
      @PathVariable Long id,
      @RequestBody(required = false) Map<String, String> body) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    String notes = (body != null) ? body.get("notes") : null;
    return ResponseEntity.ok(auditorService.submitNoClaim(email, id, notes));
  }

  private Sort parseSafeSort(String sort, String defaultField, boolean desc) {
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        Sort s = RaQueryParser.parseSort(sort);
        for (Sort.Order order : s) {
          String prop = order.getProperty();
          if (prop.equals("id")
              || prop.equals("scheduledDate")
              || prop.equals("auditDate")
              || prop.equals("stockQty")
              || prop.equals("stockValue")
              || prop.equals("completed.approvedAt")
              || prop.equals("completed.submittedAt")
              || prop.equals("store.name")
              || prop.equals("store.city.name")
              || prop.equals("store.brand.client.name")
              || prop.equals("store.brand.name")
              || prop.equals("billingRequest.lastInteractionAt")
              || prop.equals("billingRequest.submittedAt")
              || prop.equals("billingRequest.approvedAt")
              || prop.equals("billingRequest.disputedAt")) {
            return s;
          }
        }
      } catch (Exception ignored) {
      }
    }
    String normalized = RaQueryParser.normalizeSortField(defaultField);
    return desc
        ? Sort.by(Sort.Order.desc(normalized).nullsLast())
        : Sort.by(Sort.Order.asc(normalized).nullsLast());
  }

  private FilterParams parseFilter(String filter) {
    Long cityId = null;
    Long clientId = null;
    Long brandId = null;
    String q = null;
    String status = null;
    String billingStatus = null;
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
        if (root.has("billingStatus") && !root.get("billingStatus").isNull()) {
          billingStatus = root.get("billingStatus").asText(null);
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
    return new FilterParams(cityId, clientId, brandId, q, status, billingStatus, dateRange);
  }

  private record FilterParams(
      Long cityId,
      Long clientId,
      Long brandId,
      String q,
      String status,
      String billingStatus,
      DateRange dateRange) {}
}
