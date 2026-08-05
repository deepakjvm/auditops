package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.AuditorService;
import com.adjectus.silver.entity.Auditor;

@RestController
public class AuditorController {
  private final AuditorService svc;

  public AuditorController(AuditorService auditorService) {
    this.svc = auditorService;
  }

  @GetMapping("/api/auditors")
  public List<Auditor> getAll() {
    return svc.getAll();
  }
}
