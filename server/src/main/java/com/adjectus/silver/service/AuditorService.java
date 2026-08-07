package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Auditor;
import com.adjectus.silver.repository.AuditorRepository;

@Service
public class AuditorService {
  private final AuditorRepository repo;

  public AuditorService(AuditorRepository auditorRepository) {
    this.repo = auditorRepository;
  }

  public Page<Auditor> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<Auditor> getOne(long id) {
    return repo.findById(id);
  }

  public List<Auditor> getMany(List<Long> ids) {
    return repo.findAllById(ids);
  }

  public Auditor create(Auditor auditor) {
    return repo.save(auditor);
  }

  public Auditor update(Auditor auditor) {
    return repo.save(auditor);
  }

  public void delete(Auditor auditor) {
    repo.delete(auditor);
  }
}
