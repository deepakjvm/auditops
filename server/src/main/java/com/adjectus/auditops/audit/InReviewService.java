package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.notification.NotificationService;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.Vendor;

@Service
public class InReviewService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AuditService auditService;
  private final AuditorService auditorService;
  private final ProjectMgrRepository projectMgrRepository;
  private final NotificationService notificationService;

  public InReviewService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedAgentRepository assignedAgentRepository,
      AuditService auditService,
      AuditorService auditorService,
      ProjectMgrRepository projectMgrRepository,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
      NotificationService notificationService) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedAgentRepo = assignedAgentRepository;
    this.auditService = auditService;
    this.auditorService = auditorService;
    this.projectMgrRepository = projectMgrRepository;
    this.notificationService = notificationService;
  }

  public AuditSummaryResponse getAggregates(CompletedFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isInReview());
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
      if (SecurityUtils.isCurrentUserBusinessHead() && filters.pmId() != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
      }
    }
    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);
    return new AuditSummaryResponse(clientsCount, auditsCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    return repo.getInReviewClientLi(
        clientQry != null ? clientQry : "", auditService.getCurrentPmEmailOrNull(), pageable);
  }

  public Page<AuditWithAuditors> getAll(CompletedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.isInReview()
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
        AuditSpecifications.isInReview()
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

  public Long getInReviewCount() {
    return getInReviewCount(null);
  }

  public Long getInReviewCount(Long pmId) {
    Specification<Audit> spec = AuditSpecifications.isInReview();
    if (SecurityUtils.isCurrentUserBusinessHead() && pmId != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
    }
    return repo.count(spec);
  }

  @Transactional
  public AuditDetailResponse approveAudit(Long auditId, String approverEmail) {
    Audit audit =
        repo.findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + auditId));

    Completed completed = audit.getCompleted();
    if (completed == null) {
      completed = new Completed();
      completed.setSubmittedAt(LocalDateTime.now());
    } else if ("APPROVED".equalsIgnoreCase(completed.getStatus()) && completed.getApprovedAt() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audit has already been approved");
    }
    audit.setCompleted(completed);

    if (SecurityUtils.isCurrentUserPm() && approverEmail != null) {
      if (audit.getProforma() != null
          && audit.getProforma().getProjectManager() != null
          && !approverEmail.equalsIgnoreCase(audit.getProforma().getProjectManager().getEmail())) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to approve this audit");
      }
    }

    Integer effectivePhysQty =
        audit.getPhysicalStockQty() != null
            ? audit.getPhysicalStockQty()
            : completed.getPhysicalStockQty();
    if (effectivePhysQty == null || effectivePhysQty < 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Physical stock quantity is required before approving field activity");
    }
    if (audit.getPhysicalStockQty() == null) {
      audit.setPhysicalStockQty(effectivePhysQty);
    }
    if (completed.getPhysicalStockQty() == null) {
      completed.setPhysicalStockQty(effectivePhysQty);
    }

    completed.setStatus("APPROVED");
    completed.setApprovedAt(LocalDateTime.now());
    if (approverEmail != null) {
      completed.setApprovedByEmail(approverEmail);
      var pmOpt = projectMgrRepository.findByEmailIgnoreCase(approverEmail);
      if (pmOpt.isPresent()) {
        completed.setApprovedById(pmOpt.get().getId());
        completed.setApprovedByName(pmOpt.get().getName());
        completed.setApprovedBy(pmOpt.get().getName());
      } else {
        completed.setApprovedByName(approverEmail);
        completed.setApprovedBy(approverEmail);
      }
    }

    repo.save(audit);

    if (audit.getProforma() != null) {
      auditorService.checkAndTriggerProformaCompletion(audit.getProforma());
    }

    return auditService
        .getAuditDetails(auditId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Audit not found after approval"));
  }

  @Transactional
  public AuditDetailResponse rejectAudit(Long auditId, String rejectionReason, String rejectorEmail) {
    Audit audit =
        repo.findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + auditId));

    if (!auditService.canRejectFieldActivity(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot reject field activity: No selfies, QC media, or documents were uploaded by an auditor");
    }

    Completed completed = audit.getCompleted();
    if (completed == null) {
      completed = new Completed();
      completed.setSubmittedAt(LocalDateTime.now());
    } else if ("APPROVED".equalsIgnoreCase(completed.getStatus()) && completed.getApprovedAt() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audit has already been approved");
    }
    audit.setCompleted(completed);

    if (SecurityUtils.isCurrentUserPm() && rejectorEmail != null) {
      if (audit.getProforma() != null
          && audit.getProforma().getProjectManager() != null
          && !rejectorEmail.equalsIgnoreCase(audit.getProforma().getProjectManager().getEmail())) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to reject this audit");
      }
    }

    if (rejectionReason == null || rejectionReason.trim().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A rejection note explaining why the submission was rejected is required");
    }

    completed.setStatus("REJECTED");
    completed.setRejectionReason(rejectionReason.trim());
    completed.setRejectedAt(LocalDateTime.now());
    if (rejectorEmail != null) {
      completed.setRejectedByEmail(rejectorEmail);
      var pmOpt = projectMgrRepository.findByEmailIgnoreCase(rejectorEmail);
      if (pmOpt.isPresent()) {
        completed.setRejectedById(pmOpt.get().getId());
        completed.setRejectedByName(pmOpt.get().getName());
        completed.setRejectedBy(pmOpt.get().getName());
      } else {
        completed.setRejectedByName(rejectorEmail);
        completed.setRejectedBy(rejectorEmail);
      }
    }

    repo.save(audit);

    // Notify assigned auditor(s) if notification service is available
    if (notificationService != null) {
      try {
        String locName = audit.getEffectiveLocationName();
        String storeName = locName != null ? locName : "#" + audit.getId();
        String title = "Audit Submission Rejected: " + storeName;
        String message = "Your submission for " + storeName + " was rejected. Reason: " + rejectionReason.trim();
        List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
        List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
        for (AssignedEmployee ae : emps) {
          if (ae.getEmployee() != null && ae.getEmployee().getEmail() != null) {
            notificationService.createNotification(
                ae.getEmployee().getEmail(), "ROLE_AUDITOR", title, message, "WARNING", "/auditor/in-review");
          }
        }
        for (AssignedAgent av : vars) {
          if (av.getVariable() != null && av.getVariable().getEmail() != null) {
            notificationService.createNotification(
                av.getVariable().getEmail(), "ROLE_AUDITOR", title, message, "WARNING", "/auditor/in-review");
          }
        }
      } catch (Exception ignored) {
      }
    }

    return auditService
        .getAuditDetails(auditId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Audit not found after rejection"));
  }
}
