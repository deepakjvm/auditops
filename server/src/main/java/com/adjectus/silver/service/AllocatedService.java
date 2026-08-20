package com.adjectus.silver.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.adjectus.silver.dto.AllocatedClientLi;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AuditRepository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class AllocatedService {
  private final AuditRepository repo;

  public AllocatedService(AuditRepository auditRepository) {
    this.repo = auditRepository;
  }

  public Page<AllocatedClientLi> getAllocatedClientsLi(Pageable pageable) {
    return repo.getAllocatedClientsLi(pageable);
  }

  public Page<Audit> findAllocatedByClientId(Long clientId, String query, Long cityId, Pageable pageable) {
    Specification<Audit> spec = Specification.where(isAllocated())
        .and(hasClientId(clientId))
        .and(hasStoreNameLike(query))
        .and(hasCityId(cityId))
        .and(hasNoAssignedEmployees())
        .and(hasNoAssignedVendor());
    return repo.findAll(spec, pageable);
  }

  private Specification<Audit> isAllocated() {
    return (root, query, cb) -> cb.isNotNull(root.get("ongoing").get("scheduledDate"));
  }

  private Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> cb.equal(root.get("store").get("client").get("id"), clientId);
  }

  private Specification<Audit> hasStoreNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null) {
        return null;
      }
      return cb.like(cb.lower(root.get("store").get("name")), "%" + search.toLowerCase() + "%");
    };
  }

  private Specification<Audit> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("city").get("id"), cityId);
    };
  }

  private Specification<Audit> hasNoAssignedEmployees() {
    return (root, query, cb) -> {
      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

      subquery.select(assignedEmployee)
      .where(cb.equal(assignedEmployee.get("audit"), root));

      return cb.not(cb.exists(subquery));
    };
  }

  private Specification<Audit> hasNoAssignedVendor() {
    return (root, query, cb) -> cb.isNull(root.get("vendor"));
  }
}
