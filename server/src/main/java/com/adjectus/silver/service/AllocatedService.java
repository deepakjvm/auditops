package com.adjectus.silver.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.adjectus.silver.dto.AllocatedClientLi;
import com.adjectus.silver.dto.AllocatedFilters;
import com.adjectus.silver.dto.AuditWithAuditors;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;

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

  public Page<AuditWithAuditors> findAllocatedForClient(AllocatedFilters filters, Pageable pageable) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isNotOngoing())
        .and(AuditSpecifications.hasAssignedEmployees()
            .or(AuditSpecifications.hasAssignedVendor()))
        .and(AuditSpecifications.hasClientId(filters.clientId()))
        .and(AuditSpecifications.hasStoreNameLike(filters.q()))
        .and(AuditSpecifications.hasCityId(filters.cityId()))
        .and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledDateRange()));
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
}
