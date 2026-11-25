package com.adjectus.auditops.businesshead;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.adjectus.auditops.businesshead.dto.BusinessHeadDashboardResponse;
import com.adjectus.auditops.businesshead.dto.PmWorkloadDto;

@Slf4j
@RestController
@RequestMapping("/api/business-head")
@RequiredArgsConstructor
public class BusinessHeadController {

  private final BusinessHeadService businessHeadService;

  @GetMapping("/dashboard")
  public ResponseEntity<BusinessHeadDashboardResponse> getDashboard(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {

    LocalDate fromDate = parseDate(from);
    LocalDate toDate = parseDate(to);

    BusinessHeadDashboardResponse response = businessHeadService.getDashboard(fromDate, toDate);
    return ResponseEntity.ok(response);
  }

  @GetMapping("/project-managers")
  public ResponseEntity<List<PmWorkloadDto>> getProjectManagers(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) Boolean isOyo) {

    LocalDate fromDate = parseDate(from);
    LocalDate toDate = parseDate(to);

    List<PmWorkloadDto> pmList = businessHeadService.getProjectManagers(fromDate, toDate, isOyo);
    int total = pmList.size();

    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "project-managers 0-" + (total > 0 ? total - 1 : 0) + "/" + total);

    return ResponseEntity.ok().headers(headers).body(pmList);
  }

  @GetMapping("/project-managers/{id}")
  public ResponseEntity<PmWorkloadDto> getProjectManagerById(
      @PathVariable Long id,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {

    LocalDate fromDate = parseDate(from);
    LocalDate toDate = parseDate(to);

    List<PmWorkloadDto> pmList = businessHeadService.getProjectManagers(fromDate, toDate);
    return pmList.stream()
        .filter(pm -> pm.id().equals(id))
        .findFirst()
        .map(ResponseEntity::ok)
        .orElse(ResponseEntity.notFound().build());
  }

  private LocalDate parseDate(String dateStr) {
    if (dateStr == null || dateStr.isBlank()) {
      return null;
    }
    try {
      return LocalDate.parse(dateStr.trim());
    } catch (DateTimeParseException e) {
      log.warn("Failed to parse date '{}': {}", dateStr, e.getMessage());
      return null;
    }
  }
}
