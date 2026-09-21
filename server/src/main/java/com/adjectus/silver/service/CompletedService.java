package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.CompletedFilters;
import com.adjectus.silver.dto.response.AuditSummaryResponse;
import com.adjectus.silver.dto.response.AuditWithAuditors;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class CompletedService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final AuditService auditService;

  public CompletedService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedVarRepository assignedVarRepository,
      AuditService auditService) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedVarRepo = assignedVarRepository;
    this.auditService = auditService;
  }

  public AuditSummaryResponse getAggregates(CompletedFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isCompleted());
    if (filters != null) {
      if (filters.cityId() != null) {
        spec = spec.and(AuditSpecifications.hasCityId(filters.cityId()));
      }
      if (filters.clientId() != null) {
        spec = spec.and(AuditSpecifications.hasClientId(filters.clientId()));
      }
      if (filters.effectiveDateRange() != null) {
        spec = spec.and(AuditSpecifications.hasScheduledDateBetween(filters.effectiveDateRange()));
      }
      if (filters.vendorId() != null) {
        spec = spec.and(AuditSpecifications.hasVendorId(filters.vendorId()));
      }
      if (filters.employeeId() != null) {
        spec = spec.and(AuditSpecifications.hasEmployeeId(filters.employeeId()));
      }
      if (filters.variableId() != null) {
        spec = spec.and(AuditSpecifications.hasVariableId(filters.variableId()));
      }
      if (filters.brandId() != null) {
        spec = spec.and(AuditSpecifications.hasBrandId(filters.brandId()));
      }
      if (filters.q() != null && !filters.q().isBlank()) {
        String q = filters.q().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }
    }
    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);
    return new AuditSummaryResponse(clientsCount, auditsCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    return repo.getCompletedClientLi(clientQry != null ? clientQry : "", pageable);
  }

  public Page<AuditWithAuditors> getAll(CompletedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isCompleted()
            .and(AuditSpecifications.hasClientId(filters != null ? filters.clientId() : null))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveDateRange() : null))
            .and(AuditSpecifications.hasVendorId(filters != null ? filters.vendorId() : null))
            .and(AuditSpecifications.hasEmployeeId(filters != null ? filters.employeeId() : null))
            .and(AuditSpecifications.hasVariableId(filters != null ? filters.variableId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null));
    return getAuditWithAuditorsPage(spec, pageable);
  }

  public Page<AuditWithAuditors> getForClient(
      Long clientId, CompletedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isCompleted()
            .and(AuditSpecifications.hasClientId(clientId))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveDateRange() : null))
            .and(AuditSpecifications.hasVendorId(filters != null ? filters.vendorId() : null))
            .and(AuditSpecifications.hasEmployeeId(filters != null ? filters.employeeId() : null))
            .and(AuditSpecifications.hasVariableId(filters != null ? filters.variableId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null));
    return getAuditWithAuditorsPage(spec, pageable);
  }

  private Page<AuditWithAuditors> getAuditWithAuditorsPage(
      Specification<Audit> spec, Pageable pageable) {
    Page<Audit> auditsPage = repo.findAll(spec, pageable);
    List<Audit> audits = auditsPage.getContent();
    if (audits.isEmpty()) {
      return new PageImpl<>(List.of(), auditsPage.getPageable(), auditsPage.getTotalElements());
    }
    List<AssignedEmployee> assignedEmployees = assignedEmpRepo.findByAuditIn(audits);
    List<AssignedVariable> assignedVariables = assignedVarRepo.findByAuditIn(audits);
    Map<Long, List<AssignedEmployee>> assiEmpsByAudits =
        assignedEmployees.stream().collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedVariable>> assiVarsByAudits =
        assignedVariables.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));
    return new PageImpl<>(
        audits.stream()
            .map(
                (aud) ->
                    new AuditWithAuditors(
                        aud.getId(),
                        aud.getStockQty(),
                        aud.getStockValue(),
                        aud.getScheduledDate(),
                        aud.getStore(),
                        aud.getStore().getCity(),
                        aud.getVendor(),
                        aud.getCompleted(),
                        aud.getCancelled(),
                        assiEmpsByAudits.getOrDefault(aud.getId(), List.of()),
                        assiVarsByAudits.getOrDefault(aud.getId(), List.of())))
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public Long getCompletedCount() {
    return repo.count(AuditSpecifications.isCompleted());
  }
}
