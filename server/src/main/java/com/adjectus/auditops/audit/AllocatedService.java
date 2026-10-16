package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.dto.AllocatedFilters;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;

@Service
public class AllocatedService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final AssignedVendorRepository assignedVendorRepo;
  private final AuditService auditService;

  public AllocatedService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedVarRepository assignedVarRepository,
      AssignedFreelancerRepository assignedFreelancerRepository,
      AssignedVendorRepository assignedVendorRepository,
      AuditService auditService) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedVarRepo = assignedVarRepository;
    this.assignedFreelancerRepo = assignedFreelancerRepository;
    this.assignedVendorRepo = assignedVendorRepository;
    this.auditService = auditService;
  }

  private Specification<Audit> applyStatusFilter(Specification<Audit> spec, String status) {
    if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status.trim())) {
      String s = status.toLowerCase().trim();
      if ("due".equalsIgnoreCase(s)) {
        return spec.and(
            (root, query, cb) -> cb.lessThanOrEqualTo(root.get("scheduledDate"), LocalDate.now()));
      } else if ("upcoming".equalsIgnoreCase(s) || "overview".equalsIgnoreCase(s)) {
        return spec.and(
            (root, query, cb) -> cb.greaterThan(root.get("scheduledDate"), LocalDate.now()));
      } else if ("today".equalsIgnoreCase(s)) {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        return spec.and(
            (root, query, cb) ->
                cb.or(
                    cb.equal(root.get("scheduledDate"), today),
                    cb.and(
                        cb.equal(root.get("scheduledDate"), yesterday),
                        cb.or(
                            cb.equal(root.get("store").get("shift"), Shift.NIGHT_SHIFT),
                            cb.and(
                                cb.isNotNull(root.get("timeFrom")),
                                cb.isNotNull(root.get("timeTo")),
                                cb.lessThan(root.get("timeTo"), root.get("timeFrom")))))));
      }
    }
    return spec;
  }

  public AuditSummaryResponse getAggregates(AllocatedFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isAllocated());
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
      if (filters.freelancerId() != null) {
        spec = spec.and(AuditSpecifications.hasFreelancerId(filters.freelancerId()));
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
      if (SecurityUtils.isCurrentUserBusinessHead() && filters.pmId() != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
      }
    }

    Specification<Audit> baseSpec = spec;
    if (filters != null) {
      spec = applyStatusFilter(spec, filters.status());
    }

    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);

    LocalDate today = LocalDate.now();
    LocalDate yesterday = today.minusDays(1);
    long todayCount =
        repo.count(
            baseSpec.and(
                (r, q, cb) ->
                    cb.or(
                        cb.equal(r.get("scheduledDate"), today),
                        cb.and(
                            cb.equal(r.get("scheduledDate"), yesterday),
                            cb.or(
                                cb.equal(r.get("store").get("shift"), Shift.NIGHT_SHIFT),
                                cb.and(
                                    cb.isNotNull(r.get("timeFrom")),
                                    cb.isNotNull(r.get("timeTo")),
                                    cb.lessThan(r.get("timeTo"), r.get("timeFrom"))))))));
    long dueCount =
        repo.count(
            baseSpec.and(
                (r, q, cb) -> cb.lessThanOrEqualTo(r.get("scheduledDate"), LocalDate.now())));
    long upcomingCount =
        repo.count(
            baseSpec.and((r, q, cb) -> cb.greaterThan(r.get("scheduledDate"), LocalDate.now())));

    return new AuditSummaryResponse(
        clientsCount, auditsCount, todayCount, dueCount, upcomingCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);
    return repo.getAllocatedClientLi(
        clientQry != null ? clientQry : "",
        tenMinutesAgo,
        auditService.getCurrentPmEmailOrNull(),
        pageable);
  }

  public Page<AuditWithAuditors> getAll(AllocatedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isAllocated()
            .and(AuditSpecifications.hasClientId(filters != null ? filters.clientId() : null))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveDateRange() : null))
            .and(AuditSpecifications.hasVendorId(filters != null ? filters.vendorId() : null))
            .and(AuditSpecifications.hasEmployeeId(filters != null ? filters.employeeId() : null))
            .and(AuditSpecifications.hasFreelancerId(filters != null ? filters.freelancerId() : null))
            .and(AuditSpecifications.hasVariableId(filters != null ? filters.variableId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null));
    if (SecurityUtils.isCurrentUserBusinessHead() && filters != null && filters.pmId() != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
    }
    if (filters != null) {
      spec = applyStatusFilter(spec, filters.status());
    }
    return getAuditWithAuditorsPage(spec, pageable);
  }

  public Page<AuditWithAuditors> getForClient(
      Long clientId, AllocatedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isAllocated()
            .and(AuditSpecifications.hasClientId(clientId))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveDateRange() : null))
            .and(AuditSpecifications.hasVendorId(filters != null ? filters.vendorId() : null))
            .and(AuditSpecifications.hasEmployeeId(filters != null ? filters.employeeId() : null))
            .and(AuditSpecifications.hasFreelancerId(filters != null ? filters.freelancerId() : null))
            .and(AuditSpecifications.hasVariableId(filters != null ? filters.variableId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null));
    if (filters != null) {
      spec = applyStatusFilter(spec, filters.status());
    }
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
    List<AssignedFreelancer> assignedFreelancers = assignedFreelancerRepo.findByAuditIn(audits);
    List<AssignedVendor> assignedVendors = assignedVendorRepo.findByAuditIn(audits);

    Map<Long, List<AssignedEmployee>> assiEmpsByAudits =
        assignedEmployees.stream().collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedVariable>> assiVarsByAudits =
        assignedVariables.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));
    Map<Long, List<AssignedFreelancer>> assiFreeByAudits =
        assignedFreelancers.stream().collect(Collectors.groupingBy(af -> af.getAudit().getId()));
    Map<Long, List<AssignedVendor>> assiVendorsByAudits =
        assignedVendors.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));

    return new PageImpl<>(
        audits.stream()
            .map(
                (aud) ->
                    new AuditWithAuditors(
                        aud.getId(),
                        aud.getStockQty(),
                        aud.getStockValue(),
                        aud.getScheduledDate(),
                        aud.getTimeFrom(),
                        aud.getTimeTo(),
                        aud.getStore(),
                        aud.getStore().getCity(),
                        aud.getVendor(),
                        aud.getCompleted(),
                        aud.getCancelled(),
                        assiEmpsByAudits.getOrDefault(aud.getId(), List.of()),
                        assiVarsByAudits.getOrDefault(aud.getId(), List.of()),
                        assiFreeByAudits.getOrDefault(aud.getId(), List.of()),
                        assiVendorsByAudits.getOrDefault(aud.getId(), List.of())))
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public Long getAllocatedCount() {
    return getAllocatedCount(null);
  }

  public Long getAllocatedCount(Long pmId) {
    Specification<Audit> spec = AuditSpecifications.isAllocated();
    if (SecurityUtils.isCurrentUserBusinessHead() && pmId != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
    }
    return repo.count(spec);
  }
}
