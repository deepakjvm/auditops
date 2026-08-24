package com.adjectus.silver.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.adjectus.silver.dto.AllocatedClientLi;
import com.adjectus.silver.dto.AuditWithAuditors;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.AuditRepository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class AllocatedService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;

  public AllocatedService(AuditRepository auditRepository, AssignedEmpRepository assignedEmpRepository,
      AssignedVarRepository assignedVarRepository) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public Page<AllocatedClientLi> getAllocatedClientsLi(Pageable pageable) {
    return repo.getAllocatedClientsLi(pageable);
  }

  public Page<AuditWithAuditors> findAllocatedByClientId(Long clientId, String query, Long cityId, Pageable pageable) {
    Specification<Audit> spec = Specification.where(isNotOngoing())
        .and(hasClientId(clientId))
        .and(hasStoreNameLike(query))
        .and(hasCityId(cityId))
        .and(hasAssignedEmployees()
          .or(hasAssignedVendor()));
    Page<Audit> audits = repo.findAll(spec, pageable);
    List<Long> auditIds = audits.getContent().stream().map((aud) -> aud.getId()).toList();
    List<AssignedEmployee> assignedEmployees = assignedEmpRepo.findAllByAuditIdIn(auditIds);
    List<AssignedVariable> assignedVariables = assignedVarRepo.findAllByAuditIdIn(auditIds);
    return new PageImpl<>(audits.stream()
        .map((aud) -> {
          return new AuditWithAuditors(aud.getId(),
              aud.getRequestDate(),
              aud.getStockQty(),
              aud.getStockValue(),
              aud.getScheduledDate(),
              aud.getStore(),
              aud.getCity(),
              aud.getVendor(),
              aud.getCompleted(),
              aud.getCancelled(),
              assignedEmployees.stream().filter((ae) -> ae.getAudit().getId().equals(aud.getId())).toList(),
              assignedVariables.stream().filter((av) -> av.getAudit().getId().equals(aud.getId())).toList());
        })
        .toList(),
        audits.getPageable(),
        audits.getTotalElements());
  }

  private Specification<Audit> isNotOngoing() {
    return (root, query, cb) -> cb.greaterThan(root.get("scheduledDate"), LocalDate.now());
  }

  private Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> cb.equal(root.get("client").get("id"), clientId);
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
      return cb.equal(root.get("city").get("id"), cityId);
    };
  }

  private Specification<Audit> hasAssignedEmployees() {
    return (root, query, cb) -> {
      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

      subquery.select(assignedEmployee)
          .where(cb.equal(assignedEmployee.get("audit"), root));

      return cb.exists(subquery);
    };
  }

  private Specification<Audit> hasAssignedVendor() {
    return (root, query, cb) -> cb.isNotNull(root.get("vendor"));
  }
}
