package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.PendingFilters;
import com.adjectus.silver.dto.response.AuditSummaryResponse;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.exception.PendingException;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class PendingService {
  private final AuditRepository repo;
  private final AuditService auditService;

  public PendingService(AuditRepository auditRepository, AuditService auditService) {
    this.repo = auditRepository;
    this.auditService = auditService;
  }

  public AuditSummaryResponse getAggregates(PendingFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isPending());
    if (filters != null) {
      if (filters.cityId() != null) {
        spec = spec.and(AuditSpecifications.hasCityId(filters.cityId()));
      }
      if (filters.clientId() != null) {
        spec = spec.and(AuditSpecifications.hasClientId(filters.clientId()));
      }
      if (filters.brandId() != null) {
        spec = spec.and(AuditSpecifications.hasBrandId(filters.brandId()));
      }
      if (filters.effectiveDateRange() != null) {
        spec = spec.and(AuditSpecifications.hasCreationDateBetween(filters.effectiveDateRange()));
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
    return repo.getPendingClientLi(clientQry != null ? clientQry : "", pageable);
  }

  public Page<Audit> getAll(PendingFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isPending())
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(AuditSpecifications.hasClientId(filters != null ? filters.clientId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null))
            .and(
                AuditSpecifications.hasCreationDateBetween(
                    filters != null ? filters.effectiveDateRange() : null));

    if (filters != null && filters.q() != null && !filters.q().isBlank()) {
      String q = filters.q().trim();
      spec =
          spec.and(
              Specification.where(AuditSpecifications.hasStoreNameLike(q))
                  .or(AuditSpecifications.hasClientNameLike(q)));
    }
    return repo.findAll(spec, pageable);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setScheduledDate(Long id, LocalDate scheduledDate) {
    if (scheduledDate == null) {
      throw new PendingException("Scheduled date must not be null.");
    }
    if (!scheduledDate.isAfter(LocalDate.now())) {
      throw new PendingException("Scheduled date must be after the current date.");
    }

    Optional<Audit> optAudit = repo.findById(id);
    if (optAudit.isEmpty()) {
      throw new PendingException("Audit with given id does not exist.");
    }

    Audit audit = optAudit.get();

    if (audit.getCancelled() != null) {
      throw new PendingException("Cannot schedule a cancelled audit.");
    }
    if (audit.getCompleted() != null) {
      throw new PendingException("Cannot schedule a completed audit.");
    }

    if (audit.getScheduledDate() != null && !audit.getScheduledDate().isAfter(LocalDate.now())) {
      throw new PendingException(
          "Can only reschedule audits whose scheduled dates have not arrived yet.");
    }

    LocalDate prevDate = audit.getScheduledDate();
    audit.setScheduledDate(scheduledDate);
    audit.setScheduledAt(LocalDateTime.now());
    Audit saved = repo.save(audit);
    log.info("Audit ID {} successfully scheduled for date {} (previous date: {})", id, scheduledDate, prevDate);
    return saved;
  }

  public Long getPendingCount() {
    return repo.count(AuditSpecifications.isPending());
  }

  public Long getPendingFor7Days() {
    Specification<Audit> spec =
        AuditSpecifications.isPending().and(AuditSpecifications.wasRequested7DaysAgo());
    return repo.count(spec);
  }
}
