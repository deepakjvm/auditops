package com.adjectus.auditops.billing;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditService;
import com.adjectus.auditops.audit.AuditSpecifications;
import com.adjectus.auditops.audit.AuditorService;
import com.adjectus.auditops.audit.dto.CompletedFilters;
import com.adjectus.auditops.billing.dto.ApproveBillingRequest;
import com.adjectus.auditops.billing.dto.AuditBillingListItem;
import com.adjectus.auditops.billing.dto.BillingRequestDto;
import com.adjectus.auditops.billing.dto.BillingSummary;
import com.adjectus.auditops.billing.dto.DisputeBillingRequest;
import com.adjectus.auditops.billing.dto.PmBillingAggregates;
import com.adjectus.auditops.billing.dto.PmCompletedBillingAggregates;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.vendor.Vendor;

@Service
public class PmBillingService {
  private final AuditRepository auditRepository;
  private final AssignedEmpRepository assignedEmpRepository;
  private final AssignedAgentRepository assignedAgentRepository;
  private final BillingRequestRepository billingRequestRepository;
  private final AuditService auditService;
  private final AuditorService auditorService;

  public PmBillingService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedAgentRepository assignedAgentRepository,
      BillingRequestRepository billingRequestRepository,
      AuditService auditService,
      AuditorService auditorService) {
    this.auditRepository = auditRepository;
    this.assignedEmpRepository = assignedEmpRepository;
    this.assignedAgentRepository = assignedAgentRepository;
    this.billingRequestRepository = billingRequestRepository;
    this.auditService = auditService;
    this.auditorService = auditorService;
  }

  public Specification<Audit> buildSpecification(CompletedFilters filters, String billingStatus) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isCompleted());

    if (billingStatus != null && !billingStatus.isBlank()) {
      spec = spec.and(AuditSpecifications.hasBillingStatus(billingStatus));
    }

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
      if (filters.gridFilters() != null && !filters.gridFilters().isEmpty()) {
        spec = spec.and(AuditSpecifications.withGridFilters(filters.gridFilters()));
      }
    }

    return spec;
  }

  private Page<Audit> findAuditsSorted(Specification<Audit> spec, Pageable pageable) {
    Sort.Order primaryOrder = pageable.getSort().stream().findFirst().orElse(Sort.Order.desc("id"));
    Specification<Audit> sortedSpec =
        spec.and(
            AuditSpecifications.withSort(
                primaryOrder.getProperty(), primaryOrder.getDirection().name()));
    Pageable unsortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return auditRepository.findAll(sortedSpec, unsortedPageable);
  }

  @Transactional(readOnly = true)
  public Page<AuditBillingListItem> getAuditorBillingAudits(
      CompletedFilters filters, String billingStatus, Pageable pageable) {
    String status = (billingStatus != null && !billingStatus.isBlank()) ? billingStatus : "NOT_APPROVED";
    Specification<Audit> spec = buildSpecification(filters, status);
    Page<Audit> page = findAuditsSorted(spec, pageable);
    return toAuditBillingListItemPage(page);
  }

  @Transactional(readOnly = true)
  public Page<AuditBillingListItem> getCompletedBillingAudits(
      CompletedFilters filters, Pageable pageable) {
    Specification<Audit> spec = buildSpecification(filters, "APPROVED");
    Page<Audit> page = findAuditsSorted(spec, pageable);
    return toAuditBillingListItemPage(page);
  }

  @Transactional(readOnly = true)
  public Page<AuditBillingListItem> getBillingForClient(
      Long clientId, CompletedFilters filters, String billingStatus, Pageable pageable) {
    String status = (billingStatus != null && !billingStatus.isBlank()) ? billingStatus : "NOT_APPROVED";
    Specification<Audit> spec =
        buildSpecification(filters, status).and(AuditSpecifications.hasClientId(clientId));
    Page<Audit> page = findAuditsSorted(spec, pageable);
    return toAuditBillingListItemPage(page);
  }

  @Transactional(readOnly = true)
  public Page<AuditBillingListItem> getCompletedBillingForClient(
      Long clientId, CompletedFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        buildSpecification(filters, "APPROVED").and(AuditSpecifications.hasClientId(clientId));
    Page<Audit> page = findAuditsSorted(spec, pageable);
    return toAuditBillingListItemPage(page);
  }

  @Transactional(readOnly = true)
  public PmBillingAggregates getAuditorBillingAggregates(CompletedFilters filters) {
    Specification<Audit> baseSpec = buildSpecification(filters, null);
    Specification<Audit> notApprovedSpec =
        baseSpec.and(AuditSpecifications.hasBillingStatus("NOT_APPROVED"));

    long auditsCount = auditRepository.count(baseSpec);
    long clientsCount = auditService.countDistinctClients(baseSpec);

    long pendingApprovalCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("PENDING_APPROVAL")));
    long disputedCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("DISPUTED")));
    long disputedSentCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("DISPUTED_SENT")));
    long disputedRespondedCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("DISPUTED_RESPONDED")));
    long notSubmittedCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("NOT_SUBMITTED")));
    long approvedCount =
        auditRepository.count(baseSpec.and(AuditSpecifications.hasBillingStatus("APPROVED")));

    List<Audit> matchingAudits = auditRepository.findAll(notApprovedSpec);
    List<Long> auditIds = matchingAudits.stream().map(Audit::getId).toList();
    long totalClaimAmount = 0L;
    if (!auditIds.isEmpty()) {
      totalClaimAmount =
          billingRequestRepository.findByAuditIdIn(auditIds).stream()
              .filter(b -> b.getTotalAmount() != null)
              .mapToLong(BillingRequest::getTotalAmount)
              .sum();
    }

    Specification<Audit> approvedSpec =
        baseSpec.and(AuditSpecifications.hasBillingStatus("APPROVED"));
    List<Audit> approvedAudits = auditRepository.findAll(approvedSpec);
    List<Long> approvedAuditIds = approvedAudits.stream().map(Audit::getId).toList();
    long totalApprovedAmount = 0L;
    if (!approvedAuditIds.isEmpty()) {
      totalApprovedAmount =
          billingRequestRepository.findByAuditIdIn(approvedAuditIds).stream()
              .filter(b -> b.getTotalAmount() != null)
              .mapToLong(BillingRequest::getTotalAmount)
              .sum();
    }

    return new PmBillingAggregates(
        clientsCount,
        auditsCount,
        pendingApprovalCount,
        disputedCount,
        disputedSentCount,
        disputedRespondedCount,
        notSubmittedCount,
        approvedCount,
        totalClaimAmount,
        totalApprovedAmount);
  }

  @Transactional(readOnly = true)
  public PmCompletedBillingAggregates getCompletedBillingAggregates(CompletedFilters filters) {
    Specification<Audit> approvedSpec = buildSpecification(filters, "APPROVED");

    long auditsCount = auditRepository.count(approvedSpec);
    long clientsCount = auditService.countDistinctClients(approvedSpec);

    List<Audit> matchingAudits = auditRepository.findAll(approvedSpec);
    List<Long> auditIds = matchingAudits.stream().map(Audit::getId).toList();

    long totalApprovedAmount = 0L;
    if (!auditIds.isEmpty()) {
      totalApprovedAmount =
          billingRequestRepository.findByAuditIdIn(auditIds).stream()
              .filter(b -> b.getTotalAmount() != null)
              .mapToLong(BillingRequest::getTotalAmount)
              .sum();
    }

    long totalStockCounted =
        matchingAudits.stream()
            .filter(a -> a.getStockQty() != null)
            .mapToLong(Audit::getStockQty)
            .sum();

    long totalStockValueCounted =
        matchingAudits.stream()
            .filter(a -> a.getStockValue() != null)
            .mapToLong(Audit::getStockValue)
            .sum();

    return new PmCompletedBillingAggregates(
        clientsCount,
        auditsCount,
        totalApprovedAmount,
        totalStockCounted,
        totalStockValueCounted);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getBillingGroupedByClient(
      String billingStatus, String q, Pageable pageable) {
    String status = (billingStatus != null && !billingStatus.isBlank()) ? billingStatus : "ALL";
    Specification<Audit> spec = Specification.where(AuditSpecifications.isCompleted());
    if (!"ALL".equalsIgnoreCase(status)) {
      spec = spec.and(AuditSpecifications.hasBillingStatus(status));
    }

    List<Audit> audits = auditRepository.findAll(spec);
    return groupAuditsByClient(audits, q, pageable);
  }

  @Transactional(readOnly = true)
  public BillingRequestDto getBillingRequestForAudit(Long auditId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    BillingRequest billing = billingRequestRepository.findByAuditIdWithItems(auditId).orElse(null);
    return auditorService.toBillingRequestDto(billing, audit);
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto approveBilling(Long auditId, ApproveBillingRequest request) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    if (audit.getCompleted() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audit must be completed before billing can be approved");
    }

    BillingRequest billing =
        billingRequestRepository
            .findByAuditIdWithItems(auditId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "No billing request found for this audit"));

    int travelTotal = 0;
    int stayTotal = 0;
    int otherTotal = 0;

    if (billing.getItems() != null) {
      for (BillingItem item : billing.getItems()) {
        if (Boolean.TRUE.equals(item.getIsDiscarded())) {
          continue;
        }
        if (item.getPmStatus() == null || "APPROVED".equalsIgnoreCase(item.getPmStatus())) {
          item.setPmStatus("APPROVED");
          if (item.getPmAmount() == null) {
            item.setPmAmount(item.getAmount());
          }
        }
        int effectiveAmount =
            item.getPmAmount() != null
                ? item.getPmAmount()
                : (item.getAmount() != null ? item.getAmount() : 0);
        String cat = item.getCategory() != null ? item.getCategory().toUpperCase() : "EXPENSE";
        if ("TRAVEL".equals(cat) || "CONVEYANCE".equals(cat)) {
          travelTotal += effectiveAmount;
        } else if ("ACCOMMODATION".equals(cat) || "HOTEL".equals(cat) || "STAY".equals(cat)) {
          stayTotal += effectiveAmount;
        } else {
          otherTotal += effectiveAmount;
        }
      }
    }

    LocalDateTime now = LocalDateTime.now();
    billing.setStatus("APPROVED");
    billing.setDisputeStatus(null);
    billing.setApprovedAt(now);
    billing.setLastInteractionAt(now);
    billing.setTravelAmount(travelTotal);
    billing.setAccommodationAmount(stayTotal);
    billing.setOtherAmount(otherTotal);
    billing.setTotalAmount(travelTotal + stayTotal + otherTotal);
    billing.setRejectionReason(null);

    billing = billingRequestRepository.save(billing);
    return auditorService.toBillingRequestDto(billing, audit);
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto disputeBilling(Long auditId, DisputeBillingRequest request) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    BillingRequest billing =
        billingRequestRepository
            .findByAuditIdWithItems(auditId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "No billing request found for this audit"));

    if (request != null && request.items() != null && billing.getItems() != null) {
      Map<Long, DisputeBillingRequest.DisputeBillingItem> updateMap =
          request.items().stream()
              .filter(i -> i.id() != null)
              .collect(
                  Collectors.toMap(
                      DisputeBillingRequest.DisputeBillingItem::id, i -> i, (a, b) -> b));

      for (BillingItem item : billing.getItems()) {
        if (updateMap.containsKey(item.getId())) {
          var update = updateMap.get(item.getId());
          item.setPmStatus(update.pmStatus());
          if (update.pmAmount() != null) {
            item.setPmAmount(update.pmAmount());
          }
          if (update.pmNotes() != null) {
            item.setPmNotes(update.pmNotes().trim());
          }
        }
      }
    }

    LocalDateTime now = LocalDateTime.now();
    billing.setStatus("DISPUTED");
    billing.setDisputeStatus("SENT_TO_AUDITOR");
    billing.setDisputedAt(now);
    billing.setLastInteractionAt(now);
    if (request != null && request.remarks() != null && !request.remarks().isBlank()) {
      billing.setRejectionReason(request.remarks().trim());
    }

    billing = billingRequestRepository.save(billing);
    return auditorService.toBillingRequestDto(billing, audit);
  }

  private Page<AuditBillingListItem> toAuditBillingListItemPage(Page<Audit> auditsPage) {
    List<Audit> audits = auditsPage.getContent();
    if (audits.isEmpty()) {
      return new PageImpl<>(List.of(), auditsPage.getPageable(), auditsPage.getTotalElements());
    }

    List<AssignedEmployee> assignedEmployees = assignedEmpRepository.findByAuditIn(audits);
    List<AssignedAgent> assignedVariables = assignedAgentRepository.findByAuditIn(audits);
    Map<Long, List<AssignedEmployee>> assiEmpsByAudits =
        assignedEmployees.stream().collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedAgent>> assiVarsByAudits =
        assignedVariables.stream().collect(Collectors.groupingBy(av -> av.getAudit().getId()));

    List<Long> auditIds = audits.stream().map(Audit::getId).toList();
    List<BillingRequest> billingRequests =
        billingRequestRepository.findByAuditIdInWithItems(auditIds);
    Map<Long, BillingRequest> billingByAuditId =
        billingRequests.stream()
            .collect(Collectors.toMap(b -> b.getAudit().getId(), b -> b, (b1, b2) -> b1));

    List<AuditBillingListItem> items =
        audits.stream()
            .map(
                audit -> {
                  BillingRequest billingRequest = billingByAuditId.get(audit.getId());
                  BillingSummary billingSummary = toBillingSummary(billingRequest);
                  List<AssignedAgent> audVars = assiVarsByAudits.getOrDefault(audit.getId(), List.of());
                  Vendor vendor = audVars.stream()
                      .map(AssignedAgent::getVariable)
                      .filter(Objects::nonNull)
                      .map(com.adjectus.auditops.vendor.Variable::getVendor)
                      .filter(Objects::nonNull)
                      .findFirst()
                      .orElse(null);
                  return new AuditBillingListItem(
                      audit.getId(),
                      audit.getStockQty(),
                      audit.getStockValue(),
                      audit.getScheduledDate(),
                      audit.getStore(),
                      audit.getEffectiveCity(),
                      vendor,
                      audit.getCompleted(),
                      audit.getCancelled(),
                      assiEmpsByAudits.getOrDefault(audit.getId(), List.of()),
                      audVars,
                      billingSummary,
                      audit.getHotel());
                })
            .toList();

    return new PageImpl<>(items, auditsPage.getPageable(), auditsPage.getTotalElements());
  }

  private BillingSummary toBillingSummary(BillingRequest billingRequest) {
    if (billingRequest == null) {
      return new BillingSummary(
          null, "NOT_SUBMITTED", null, 0, 0, 0, 0, null, null, null, null, null, 0, 0, null);
    }
    int disputedCount = 0;
    if (billingRequest.getItems() != null) {
      disputedCount =
          (int)
              billingRequest.getItems().stream()
                  .filter(
                      i ->
                          !Boolean.TRUE.equals(i.getIsDiscarded())
                              && i.getPmStatus() != null
                              && ("INVALID".equalsIgnoreCase(i.getPmStatus())
                                  || "AMOUNT_DISPUTED".equalsIgnoreCase(i.getPmStatus())))
                  .count();
    }
    return new BillingSummary(
        billingRequest.getId(),
        billingRequest.getStatus(),
        billingRequest.getDisputeStatus(),
        billingRequest.getTotalAmount() != null ? billingRequest.getTotalAmount() : 0,
        billingRequest.getTravelAmount() != null ? billingRequest.getTravelAmount() : 0,
        billingRequest.getAccommodationAmount() != null ? billingRequest.getAccommodationAmount() : 0,
        billingRequest.getOtherAmount() != null ? billingRequest.getOtherAmount() : 0,
        billingRequest.getNotes(),
        billingRequest.getSubmittedAt(),
        billingRequest.getApprovedAt(),
        billingRequest.getDisputedAt(),
        billingRequest.getLastInteractionAt(),
        billingRequest.getItems() != null ? billingRequest.getItems().size() : 0,
        disputedCount,
        billingRequest.getRejectionReason());
  }

  private Page<ClientListItem> groupAuditsByClient(
      List<Audit> audits, String q, Pageable pageable) {
    Map<Client, Long> clientCounts =
        audits.stream()
            .filter(
                a ->
                    a.getStore() != null
                        && a.getStore().getBrand() != null
                        && a.getStore().getBrand().getClient() != null)
            .collect(
                Collectors.groupingBy(
                    a -> a.getStore().getBrand().getClient(), Collectors.counting()));

    String qLower = (q != null && !q.isBlank()) ? q.toLowerCase().trim() : null;

    List<ClientListItem> items =
        clientCounts.entrySet().stream()
            .filter(
                entry -> {
                  if (qLower == null) return true;
                  Client c = entry.getKey();
                  return (c.getName() != null && c.getName().toLowerCase().contains(qLower))
                      || (c.getRegionalBizMgr() != null
                          && c.getRegionalBizMgr().toLowerCase().contains(qLower));
                })
            .map(
                entry ->
                    new ClientListItem(
                        entry.getKey().getId(),
                        entry.getKey().getName(),
                        entry.getKey().getRegionalBizMgr(),
                        entry.getKey().getRbmNum(),
                        entry.getValue()))
            .sorted(Comparator.comparing(ClientListItem::auditsCnt).reversed())
            .toList();

    int start = (int) pageable.getOffset();
    if (start >= items.size()) {
      return new PageImpl<>(Collections.emptyList(), pageable, items.size());
    }
    int end = Math.min(start + pageable.getPageSize(), items.size());
    return new PageImpl<>(items.subList(start, end), pageable, items.size());
  }
}
