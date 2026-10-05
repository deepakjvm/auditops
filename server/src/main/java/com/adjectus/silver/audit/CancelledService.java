package com.adjectus.silver.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import com.adjectus.silver.audit.dto.AuditSummaryResponse;
import com.adjectus.silver.audit.dto.CancelledFilters;
import com.adjectus.silver.client.dto.ClientListItem;

@Service
public class CancelledService {
  private final AuditRepository repo;
  private final AuditService auditService;

  public CancelledService(AuditRepository auditRepository, AuditService auditService) {
    this.repo = auditRepository;
    this.auditService = auditService;
  }

  public Specification<Audit> buildSpecification(CancelledFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isCancelled());
    if (filters != null) {
      if (filters.clientId() != null) {
        spec = spec.and(AuditSpecifications.hasClientId(filters.clientId()));
      }
      if (filters.brandId() != null) {
        spec = spec.and(AuditSpecifications.hasBrandId(filters.brandId()));
      }
      if (filters.cityId() != null) {
        spec = spec.and(AuditSpecifications.hasCityId(filters.cityId()));
      }
      if (filters.effectiveDateRange() != null) {
        spec = spec.and(AuditSpecifications.hasCancelledDateBetween(filters.effectiveDateRange()));
      }
      if (filters.q() != null && !filters.q().isBlank()) {
        String q = filters.q().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }
    }
    return spec;
  }

  public AuditSummaryResponse getAggregates(CancelledFilters filters) {
    Specification<Audit> spec = buildSpecification(filters);
    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);
    return new AuditSummaryResponse(clientsCount, auditsCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    return repo.getCancelledClientLi(clientQry != null ? clientQry : "", pageable);
  }

  public Page<Audit> getAll(CancelledFilters filters, Pageable pageable) {
    Specification<Audit> spec = buildSpecification(filters);
    return repo.findAll(spec, pageable);
  }

  public Long getCancelledCount() {
    return repo.count(AuditSpecifications.isCancelled());
  }
}
