package com.adjectus.silver.service;

import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.VariableRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class VariableService {
  private final VariableRepository repo;

  public VariableService(VariableRepository variableRepository) {
    this.repo = variableRepository;
  }

  public List<Variable> getAll() {
    return repo.findAll();
  }

  public Page<Variable> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public List<Variable> getByVendorId(Long vendorId) {
    return repo.findByVendorId(vendorId);
  }

  public Page<Variable> getAllWithFilters(Long vendorId, String q, Pageable pageable) {
    Specification<Variable> spec =
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (vendorId != null) {
            predicates.add(cb.equal(root.get("vendor").get("id"), vendorId));
          }
          if (q != null && !q.isBlank()) {
            String pattern = "%" + q.toLowerCase().trim() + "%";
            predicates.add(
                cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("phoneNum")), pattern)));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

    return repo.findAll(spec, pageable);
  }

  public Optional<Variable> getOne(long id) {
    return repo.findById(id);
  }

  public List<Variable> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Variable create(Variable variable) {
    return repo.save(variable);
  }

  public Variable update(Variable variable) {
    return repo.save(variable);
  }

  public void delete(Variable variable) {
    repo.delete(variable);
  }
}
