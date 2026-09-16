package com.adjectus.silver.controller;

import com.adjectus.silver.dto.response.CityCount;
import com.adjectus.silver.dto.response.ClientCount;
import com.adjectus.silver.dto.response.Upcoming;
import com.adjectus.silver.service.AuditService;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditController {
  private final AuditService svc;

  public AuditController(AuditService auditService) {
    this.svc = auditService;
  }

  @GetMapping("/api/audits/upcoming")
  public ResponseEntity<List<Upcoming>> getUpcoming() throws Exception {
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "upcomingAudits 0-20/20");

    return ResponseEntity.ok().headers(headers).body(svc.getUpcoming());
  }

  @GetMapping("/api/audits/todayCount")
  public Long getTodayCount() {
    return svc.getTodayCount();
  }

  @GetMapping("/api/audits/byCity")
  public ResponseEntity<List<CityCount>> getAuditsByCity() {
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByCity 0-20/20");

    return ResponseEntity.ok().headers(headers).body(svc.getAuditsByCity());
  }

  @GetMapping("/api/audits/byClient")
  public ResponseEntity<List<ClientCount>> getAuditsByClient() {
    List<ClientCount> clients = svc.getAuditsByClient();
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "auditsByClient 0-" + clients.size() + "/" + clients.size());

    return ResponseEntity.ok().headers(headers).body(clients);
  }
}
