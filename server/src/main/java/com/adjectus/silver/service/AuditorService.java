package com.adjectus.silver.service;

import java.util.List;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Auditor;
import com.adjectus.silver.repository.AuditorRepository;

@RestController
public class AuditorService {
  private final AuditorRepository repo;

  public AuditorService(AuditorRepository auditorRepository) {
    this.repo = auditorRepository;
  }

  public List<Auditor> getAll() {
    return repo.findAll();
  }
}
