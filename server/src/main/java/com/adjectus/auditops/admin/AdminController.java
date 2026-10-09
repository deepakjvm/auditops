package com.adjectus.auditops.admin;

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
import com.adjectus.auditops.admin.dto.AdminDashboardResponse;
import com.adjectus.auditops.admin.dto.PmWorkloadDto;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

  private final AdminService adminService;

  @GetMapping("/dashboard")
  public ResponseEntity<AdminDashboardResponse> getDashboard(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {

    LocalDate fromDate = parseDate(from);
    LocalDate toDate = parseDate(to);

    AdminDashboardResponse response = adminService.getDashboard(fromDate, toDate);
    return ResponseEntity.ok(response);
  }

  @GetMapping("/project-managers")
  public ResponseEntity<List<PmWorkloadDto>> getProjectManagers(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {

    LocalDate fromDate = parseDate(from);
    LocalDate toDate = parseDate(to);

    List<PmWorkloadDto> pmList = adminService.getProjectManagers(fromDate, toDate);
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

    List<PmWorkloadDto> pmList = adminService.getProjectManagers(fromDate, toDate);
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
