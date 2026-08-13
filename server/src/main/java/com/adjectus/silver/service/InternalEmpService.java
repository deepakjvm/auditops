package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.InternalEmployee;
import com.adjectus.silver.repository.InternalEmpRepository;

@Service
public class InternalEmpService {
  private final InternalEmpRepository repo;

  public InternalEmpService(InternalEmpRepository internalEmployeeRepository) {
    this.repo = internalEmployeeRepository;
  }

  public Page<InternalEmployee> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<InternalEmployee> getOne(long id) {
    return repo.findById(id);
  }

  public List<InternalEmployee> getMany(List<Long> ids) {
    return repo.findAllById(ids);
  }

  public InternalEmployee create(InternalEmployee auditor) {
    return repo.save(auditor);
  }

  public InternalEmployee update(InternalEmployee auditor) {
    return repo.save(auditor);
  }

  public void delete(InternalEmployee auditor) {
    repo.delete(auditor);
  }

  public List<InternalEmployee> findAll() {
    return repo.findAll();
  }

  public List<InternalEmployee> findAllById(List<Long> ids) {
    return repo.findAllById(ids);
  }
}
