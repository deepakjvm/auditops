package com.adjectus.silver.service;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AuditRepository;

@Service
public class AuditService {
  private final AuditRepository repo;

  public AuditService(AuditRepository auditRepository) {
    this.repo = auditRepository;
  }

  public Page<Audit> findByClientId(Long id, Pageable pageable) {
    return repo.findByClientId(id, pageable);
  }

  public Page<Audit> getAllWithFilter(Pageable pageable, String filterProp, Object filterVal) {
    Specification<Audit> spec = (root, query, cb) -> cb.equal(root.get(filterProp), filterVal);
    return repo.findAll(spec, pageable);
  }

  public Page<Audit> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<Audit> getOne(long id) {
    return repo.findById(id);
  }
}
