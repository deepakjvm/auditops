package com.adjectus.auditops.retention;

import com.adjectus.auditops.security.SecurityUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/retention")
public class RetentionAdminController {

  private final RetentionPolicyService retentionService;

  public RetentionAdminController(RetentionPolicyService retentionService) {
    this.retentionService = retentionService;
  }

  @GetMapping("/status")
  public ResponseEntity<Map<String, Object>> getRetentionStatus() {
    if (!SecurityUtils.isCurrentUserBusinessHead() && !SecurityUtils.isCurrentUserPm()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    LocalDate now = LocalDate.now();
    LocalDateTime qcVideoCutoff = retentionService.calculateQcVideoCutoff(now);
    LocalDateTime activityDocsCutoff = retentionService.calculateAuditActivityDocumentsCutoff(now);

    return ResponseEntity.ok(
        Map.of(
            "currentDate", now.toString(),
            "qcVideoCutoff", qcVideoCutoff.toString(),
            "qcVideoRule", "Older than the last quarter (neither in current nor last quarter)",
            "activityDocumentsCutoff", activityDocsCutoff.toString(),
            "activityDocumentsRule", "Does not belong to current or last year"));
  }

  @PostMapping("/purge-qc-videos")
  public ResponseEntity<Map<String, Object>> purgeQcVideos(
      @RequestParam(value = "referenceDate", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate referenceDate) {
    if (!SecurityUtils.isCurrentUserBusinessHead()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only Business Head can trigger retention purges");
    }

    LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
    int purged = retentionService.purgeOldQcVideos(ref);

    return ResponseEntity.ok(
        Map.of(
            "success", true,
            "purgedCount", purged,
            "cutoff", retentionService.calculateQcVideoCutoff(ref).toString(),
            "referenceDate", ref.toString()));
  }

  @PostMapping("/purge-activity-documents")
  public ResponseEntity<Map<String, Object>> purgeActivityDocuments(
      @RequestParam(value = "referenceDate", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate referenceDate) {
    if (!SecurityUtils.isCurrentUserBusinessHead()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only Business Head can trigger retention purges");
    }

    LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
    Map<String, Integer> result = retentionService.purgeOldAuditActivityDocuments(ref);

    return ResponseEntity.ok(
        Map.of(
            "success", true,
            "purgedCounts", result,
            "cutoff", retentionService.calculateAuditActivityDocumentsCutoff(ref).toString(),
            "referenceDate", ref.toString()));
  }
}
