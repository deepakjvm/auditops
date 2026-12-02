package com.adjectus.auditops.audit;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.Vendor;

@Service
public class CompletedService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AuditService auditService;

  public CompletedService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedAgentRepository assignedAgentRepository,
      AuditService auditService) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedAgentRepo = assignedAgentRepository;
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
      if (SecurityUtils.isCurrentUserBusinessHead()) {
        if (filters.pmId() != null) {
          spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
        }
        if (Boolean.TRUE.equals(filters.isOyo())) {
          spec = spec.and(AuditSpecifications.isOyoPool());
        } else if (Boolean.FALSE.equals(filters.isOyo())) {
          spec = spec.and(org.springframework.data.jpa.domain.Specification.not(AuditSpecifications.isOyoPool()));
        }
      }
    }
    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);
    return new AuditSummaryResponse(clientsCount, auditsCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    return repo.getCompletedClientLi(
        clientQry != null ? clientQry : "", auditService.getCurrentPmEmailOrNull(), pageable);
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
    if (SecurityUtils.isCurrentUserBusinessHead() && filters != null && filters.pmId() != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
    }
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
    List<AssignedAgent> assignedVariables = assignedAgentRepo.findByAuditIn(audits);
    Map<Long, List<AssignedEmployee>> assiEmpsByAudits =
        assignedEmployees.stream().collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedAgent>> assiVarsByAudits =
        assignedVariables.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));
    return new PageImpl<>(
        audits.stream()
            .map(
                (aud) -> {
                  List<AssignedAgent> audVars = assiVarsByAudits.getOrDefault(aud.getId(), List.of());
                  Vendor vendor = audVars.stream()
                      .map(AssignedAgent::getVariable)
                      .filter(Objects::nonNull)
                      .map(Variable::getVendor)
                      .filter(Objects::nonNull)
                      .findFirst()
                      .orElse(null);
                  return new AuditWithAuditors(
                      aud.getId(),
                      aud.getStockQty(),
                      aud.getStockValue(),
                      aud.getScheduledDate(),
                      aud.getTimeFrom(),
                      aud.getTimeTo(),
                      aud.getStore(),
                      aud.getEffectiveCity(),
                      vendor,
                      aud.getCompleted(),
                      aud.getCancelled(),
                      assiEmpsByAudits.getOrDefault(aud.getId(), List.of()),
                      audVars,
                      List.of(),
                      List.of(),
                      aud.getHotel());
                })
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public Long getCompletedCount() {
    return getCompletedCount(null, null);
  }

  public Long getCompletedCount(Long pmId) {
    return getCompletedCount(pmId, null);
  }

  public Long getCompletedCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isCompleted();
    if (SecurityUtils.isCurrentUserBusinessHead()) {
      if (pmId != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
      }
      if (Boolean.TRUE.equals(isOyo)) {
        spec = spec.and(AuditSpecifications.isOyoPool());
      } else if (Boolean.FALSE.equals(isOyo)) {
        spec = spec.and(org.springframework.data.jpa.domain.Specification.not(AuditSpecifications.isOyoPool()));
      }
    }
    return repo.count(spec);
  }
}
