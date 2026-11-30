package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.audit.AuditRescheduling;
import com.adjectus.auditops.audit.AuditReschedulingRepository;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.PendingFilters;
import com.adjectus.auditops.client.dto.ClientListItem;

import com.adjectus.auditops.security.SecurityUtils;

@Slf4j
@Service
public class PendingService {
  private final AuditRepository repo;
  private final AuditService auditService;
  private final AuditReschedulingRepository auditReschedulingRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final BusinessHeadRepository businessHeadRepo;

  @org.springframework.beans.factory.annotation.Autowired
  public PendingService(
      AuditRepository auditRepository,
      AuditService auditService,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          AuditReschedulingRepository auditReschedulingRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          BusinessHeadRepository businessHeadRepo) {
    this.repo = auditRepository;
    this.auditService = auditService;
    this.auditReschedulingRepo = auditReschedulingRepo;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
  }

  public PendingService(AuditRepository auditRepository, AuditService auditService) {
    this(auditRepository, auditService, null, null, null);
  }

  public AuditSummaryResponse getAggregates(PendingFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isUnscheduled());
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
    return repo.getPendingClientLi(
        clientQry != null ? clientQry : "", auditService.getCurrentPmEmailOrNull(), pageable);
  }

  public Page<Audit> getAll(PendingFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isUnscheduled())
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
    if (SecurityUtils.isCurrentUserBusinessHead() && filters != null && filters.pmId() != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
    }
    return repo.findAll(spec, pageable);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setAuditDate(Long id, LocalDate auditDate) {
    return setScheduledDate(id, auditDate, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setAuditDate(Long id, LocalDate auditDate, String reason) {
    return setScheduledDate(id, auditDate, reason);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setScheduledDate(Long id, LocalDate scheduledDate) {
    return setScheduledDate(id, scheduledDate, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setScheduledDate(Long id, LocalDate scheduledDate, String reason) {
    if (scheduledDate == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scheduled date must not be null.");
    }
    if (!scheduledDate.isAfter(LocalDate.now())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Scheduled date must be after the current date.");
    }

    Optional<Audit> optAudit = repo.findById(id);
    if (optAudit.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audit with given id does not exist.");
    }

    Audit audit = optAudit.get();

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot schedule a cancelled audit.");
    }
    if (audit.getCompleted() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot schedule a completed audit.");
    }

    LocalDate prevDate = audit.getScheduledDate();
    boolean isReschedule = (prevDate != null && !prevDate.equals(scheduledDate));
    if (isReschedule) {
      if (reason == null || reason.trim().isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Reason for rescheduling is required.");
      }
      if (!prevDate.isAfter(LocalDate.now())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Can only reschedule audits whose scheduled dates have not arrived yet.");
      }
    }

    audit.setScheduledDate(scheduledDate);
    Audit saved = repo.save(audit);

    if (isReschedule && auditReschedulingRepo != null) {
      AuditRescheduling history = new AuditRescheduling();
      history.setAudit(saved);
      history.setPreviousDate(prevDate);
      history.setNewDate(scheduledDate);
      history.setReason(reason.trim());
      history.setRescheduledAt(LocalDateTime.now());
      populateRescheduledBy(history);
      auditReschedulingRepo.save(history);
    }

    log.info("Audit ID {} successfully scheduled for date {} (previous date: {})", id, scheduledDate, prevDate);
    return saved;
  }

  private void populateRescheduledBy(AuditRescheduling rescheduling) {
    SecurityUtils.getCurrentUserEmail()
        .ifPresent(
            email -> {
              rescheduling.setRescheduledByEmail(email);
              if (projectMgrRepo != null) {
                projectMgrRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(pm -> rescheduling.setRescheduledByName(pm.getName()));
              }
              if (rescheduling.getRescheduledByName() == null && businessHeadRepo != null) {
                businessHeadRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(bh -> rescheduling.setRescheduledByName(bh.getName()));
              }
            });
    if (rescheduling.getRescheduledByName() == null) {
      rescheduling.setRescheduledByName("System");
    }
  }

  public Long getPendingCount() {
    return getPendingCount(null, null);
  }

  public Long getPendingCount(Long pmId) {
    return getPendingCount(pmId, null);
  }

  public Long getPendingCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isUnscheduled();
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

  public Long getPendingFor7Days() {
    return getPendingFor7Days(null, null);
  }

  public Long getPendingFor7Days(Long pmId) {
    return getPendingFor7Days(pmId, null);
  }

  public Long getPendingFor7Days(Long pmId, Boolean isOyo) {
    Specification<Audit> spec =
        AuditSpecifications.isUnscheduled().and(AuditSpecifications.wasRequested7DaysAgo());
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
