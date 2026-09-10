package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.AllocatedFilters;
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
public class AllocatedService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;

  public AllocatedService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedVarRepository assignedVarRepository) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public Page<ClientListItem> getClientLi(Pageable pageable) {
    return repo.getAllocatedClientLi(pageable);
  }

  public Page<AuditWithAuditors> findAllocatedForClient(
      AllocatedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isAllocated()
            .and(AuditSpecifications.hasClientId(filters.clientId()))
            .and(AuditSpecifications.hasStoreNameLike(filters.q()))
            .and(AuditSpecifications.hasCityId(filters.cityId()))
            .and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledDateRange()));
    Page<Audit> auditsPage = repo.findAll(spec, pageable);
    List<Audit> audits = auditsPage.getContent();
    List<AssignedEmployee> assignedEmployees = assignedEmpRepo.findByAuditIn(audits);
    List<AssignedVariable> assignedVariables = assignedVarRepo.findByAuditIn(audits);
    Map<Long, List<AssignedEmployee>> assiEmpsByAudits =
        assignedEmployees.stream().collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedVariable>> assiVarsByAudits =
        assignedVariables.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));
    return new PageImpl<>(
        audits.stream()
            .map(
                (aud) -> {
                  return new AuditWithAuditors(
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
                      assiVarsByAudits.getOrDefault(aud.getId(), List.of()));
                })
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public Long getAllocatedCount() {
    return repo.count(AuditSpecifications.isAllocated());
  }
}
