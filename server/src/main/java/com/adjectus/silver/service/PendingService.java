package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.PendingFilters;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.exception.PendingException;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class PendingService {
  private final AuditRepository repo;

  public PendingService(AuditRepository auditRepository) {
    this.repo = auditRepository;
  }

  public Page<ClientListItem> getClientLi(Pageable pageable) {
    return repo.getPendingClientLi(pageable);
  }

  public Page<Audit> getAll(PendingFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isPending())
            .and(AuditSpecifications.hasCityId(filters.cityId()))
            .and(AuditSpecifications.hasClientId(filters.clientId()))
            .and(AuditSpecifications.hasStoreNameLike(filters.q()));
    return repo.findAll(spec, pageable);
  }

  public Audit setScheduledDate(Long id, LocalDate scheduledDate) {
    Optional<Audit> optAudit = repo.findById(id);
    if (optAudit.isEmpty()) {
      throw new PendingException("Audit with given id does not exist.");
    }
    if (!scheduledDate.isAfter(LocalDate.now())) {
      throw new PendingException("Scheduled date must be after the current date.");
    }

    Audit audit = optAudit.get();

    if (audit.getScheduledDate() != null && !audit.getScheduledDate().isAfter(LocalDate.now())) {
      throw new PendingException(
          "Can only reschedule audits whose scheduled dates have not arrived yet.");
    }

    audit.setScheduledDate(scheduledDate);
    return repo.save(audit);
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
