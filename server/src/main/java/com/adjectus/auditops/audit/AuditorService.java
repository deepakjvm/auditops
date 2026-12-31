package com.adjectus.auditops.audit;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.persistence.criteria.JoinType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.audit.dto.AuditQcMediaDto;
import com.adjectus.auditops.audit.dto.AuditQcMediaResponse;
import com.adjectus.auditops.audit.dto.AuditSelfieDto;
import com.adjectus.auditops.audit.dto.AuditSelfiesResponse;
import com.adjectus.auditops.audit.dto.AuditorAuditItem;
import com.adjectus.auditops.audit.dto.AuditorCompleteRequest;
import com.adjectus.auditops.audit.dto.AuditorCompletedAggregates;
import com.adjectus.auditops.audit.dto.AuditorRunningAggregates;
import com.adjectus.auditops.audit.dto.AuditorProfileResponse;
import com.adjectus.auditops.audit.dto.AuditorUpcomingAggregates;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.billing.BillingItem;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.billing.BillingRequestApproval;
import com.adjectus.auditops.billing.BillingRequestRepository;
import com.adjectus.auditops.billing.dto.BillingItemDto;
import com.adjectus.auditops.billing.dto.BillingRequestDto;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.billing.dto.BillingSummary;
import com.adjectus.auditops.billing.dto.SubmitBillingRequest;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.notification.NotificationService;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditorService {

  private final AuditRepository auditRepository;
  private final InternalAuditorRepository employeeRepository;
  private final VariableRepository variableRepository;
  private final AssignedEmpRepository assignedEmpRepository;
  private final AssignedAgentRepository assignedAgentRepository;
  private final AuditSelfieRepository auditSelfieRepository;
  private final AuditQcMediaRepository auditQcMediaRepository;
  private final CompletedRepository completedRepository;
  private final BillingRequestRepository billingRequestRepository;
  private final StorageService storageService;
  private final NotificationService notificationService;
  private final com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepository;
  private final com.adjectus.auditops.internalauditor.InternalAuditorService internalAuditorService;

  public record AuditorIdentity(
      Long id,
      String name,
      String email,
      String phoneNum,
      String type,
      Long vendorId,
      String vendorName,
      String avatar) {}

  public AuditorIdentity getAuditorIdentity(String email) {
    String cleanEmail = email.toLowerCase().trim();

    var empOpt = employeeRepository.findByEmailIgnoreCase(cleanEmail);
    if (empOpt.isPresent()) {
      InternalAuditor emp = empOpt.get();
      return new AuditorIdentity(
          emp.getId(),
          emp.getName(),
          emp.getEmail(),
          emp.getPhoneNum(),
          "EMPLOYEE",
          null,
          null,
          null);
    }

    if (projectMgrRepository != null && internalAuditorService != null) {
      var pmOpt = projectMgrRepository.findByEmailIgnoreCase(cleanEmail);
      if (pmOpt.isPresent()) {
        InternalAuditor emp = internalAuditorService.ensureInternalAuditorForPm(pmOpt.get());
        if (emp != null) {
          return new AuditorIdentity(
              emp.getId(),
              emp.getName(),
              emp.getEmail(),
              emp.getPhoneNum(),
              "EMPLOYEE",
              null,
              null,
              null);
        }
      }
    }

    throw new ResponseStatusException(
        HttpStatus.NOT_FOUND, "Auditor not found with email: " + email);
  }

  @Transactional(readOnly = true)
  public AuditorProfileResponse getProfile(String email) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> baseAuditorSpec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    Specification<Audit> assignedSpec =
        baseAuditorSpec
            .and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")));

    LocalDate today = LocalDate.now();
    LocalDate next7Days = today.plusDays(7);

    Specification<Audit> todaySpec =
        assignedSpec.and((root, query, cb) -> cb.equal(root.get("auditDate"), today));

    Specification<Audit> next7DaysSpec =
        assignedSpec.and(
            (root, query, cb) -> cb.between(root.get("auditDate"), today, next7Days));

    Specification<Audit> completedSpec =
        baseAuditorSpec.and(AuditSpecifications.isCompleted());

    Specification<Audit> runningSpec =
        assignedSpec
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("auditDate"), today));

    long assignedCount = auditRepository.count(assignedSpec);
    long todayCount = auditRepository.count(todaySpec);
    long runningCount = auditRepository.count(runningSpec);
    long next7DaysCount = auditRepository.count(next7DaysSpec);

    List<Audit> completedAudits = auditRepository.findAll(completedSpec);
    List<Long> completedAuditIds = completedAudits.stream().map(Audit::getId).toList();
    java.util.Set<Long> approvedAuditIds = new java.util.HashSet<>();
    if (!completedAuditIds.isEmpty()) {
      for (BillingRequest br : billingRequestRepository.findByAnyAuditIdIn(completedAuditIds)) {
        if ("APPROVED".equalsIgnoreCase(br.getStatus())) {
          if (br.getAudit() != null && br.getAudit().getId() != null) {
            approvedAuditIds.add(br.getAudit().getId());
          }
          if (br.getAudits() != null) {
            for (Audit a : br.getAudits()) {
              if (a.getId() != null) approvedAuditIds.add(a.getId());
            }
          }
        }
      }
      approvedAuditIds.retainAll(completedAuditIds);
    }
    long fullyCompletedCount = approvedAuditIds.size();
    long billingCount = completedAudits.size() - fullyCompletedCount;

    long totalStockCounted =
        completedAudits.stream()
            .mapToLong(a -> a.getStockQty() != null ? a.getStockQty() : 0)
            .sum();

    long totalStockValueCounted =
        completedAudits.stream()
            .mapToLong(a -> a.getStockValue() != null ? a.getStockValue() : 0)
            .sum();

    return new AuditorProfileResponse(
        identity.id(),
        identity.name(),
        identity.email(),
        identity.phoneNum(),
        "ROLE_AUDITOR",
        identity.type(),
        identity.vendorId(),
        identity.vendorName(),
        identity.avatar(),
        new AuditorProfileResponse.AuditorStats(
            assignedCount,
            todayCount,
            next7DaysCount,
            fullyCompletedCount,
            totalStockCounted,
            totalStockValueCounted,
            runningCount,
            billingCount));
  }

  @Transactional(readOnly = true)
  public long getNext7DaysCount(String email) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> baseAuditorSpec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    Specification<Audit> assignedSpec =
        baseAuditorSpec
            .and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")));

    LocalDate today = LocalDate.now();
    LocalDate next7Days = today.plusDays(7);

    Specification<Audit> next7DaysSpec =
        assignedSpec.and(
            (root, query, cb) -> cb.between(root.get("auditDate"), today, next7Days));

    return auditRepository.count(next7DaysSpec);
  }

  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getAudits(
      String email, String status, String q, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status.trim())) {
      switch (status.toLowerCase().trim()) {
        case "today" -> {
          LocalDate today = LocalDate.now();
          spec =
              spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
                  .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
                  .and((root, query, cb) -> cb.equal(root.get("auditDate"), today));
        }
        case "upcoming" ->
            spec =
                spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
                    .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
                    .and(
                        (root, query, cb) ->
                            cb.greaterThan(root.get("auditDate"), LocalDate.now()));
        case "due" ->
            spec =
                spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
                    .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
                    .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
                    .and(
                        (root, query, cb) ->
                            cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now()));
        case "completed" -> spec = spec.and(AuditSpecifications.isCompleted());
        case "cancelled" ->
            spec = spec.and((root, query, cb) -> cb.isNotNull(root.get("cancelled")));
        default -> {}
      }
    }

    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    return getAuditorAuditItemsPage(spec, identity, pageable);
  }



  private static Specification<Audit> matchesAuditorSearch(String q) {
    String qLower = q.toLowerCase().trim();
    String queryLower = "%" + qLower + "%";
    return (root, query, cb) -> {
      var storeJoin = root.join("store", JoinType.LEFT);
      var storeCity = storeJoin.join("city", JoinType.LEFT);
      var storeBrand = storeJoin.join("brand", JoinType.LEFT);
      var storeClient = storeBrand.join("client", JoinType.LEFT);
      var hotelJoin = root.join("hotel", JoinType.LEFT);
      var hotelCity = hotelJoin.join("address", JoinType.LEFT).join("city", JoinType.LEFT);

      var baseMatch =
          cb.or(
              cb.like(cb.lower(storeJoin.get("name")), queryLower),
              cb.like(cb.lower(storeJoin.get("code")), queryLower),
              cb.like(cb.lower(storeCity.get("name")), queryLower),
              cb.like(cb.lower(storeBrand.get("name")), queryLower),
              cb.like(cb.lower(storeClient.get("name")), queryLower),
              cb.like(cb.lower(hotelJoin.get("oyoName")), queryLower),
              cb.like(cb.lower(hotelJoin.get("name")), queryLower),
              cb.like(cb.lower(hotelJoin.get("code")), queryLower),
              cb.like(cb.lower(hotelCity.get("name")), queryLower));

      if ("oyo".contains(qLower)) {
        return cb.or(baseMatch, cb.isNotNull(root.get("hotel")));
      }
      return baseMatch;
    };
  }

  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getUpcomingAudits(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      String status,
      Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and((root, query, cb) -> cb.greaterThan(root.get("auditDate"), LocalDate.now()));

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status.trim())) {
      if ("today".equalsIgnoreCase(status.trim())) {
        spec = spec.and((root, query, cb) -> cb.disjunction());
      } else if ("upcoming".equalsIgnoreCase(status.trim())) {
        spec =
            spec.and(
                (root, query, cb) ->
                    cb.greaterThan(root.get("auditDate"), LocalDate.now()));
      }
    }

    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    return getAuditorAuditItemsPage(spec, identity, pageable);
  }



  @Transactional(readOnly = true)
  public AuditorUpcomingAggregates getUpcomingAggregates(
      String email, Long clientId, Long cityId, Long brandId, String q, DateRange dateRange) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and((root, query, cb) -> cb.greaterThan(root.get("auditDate"), LocalDate.now()));

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    long auditsCount = matchingAudits.size();
    long todayCount = 0L;
    long clientsCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                            && a.getStore().getBrand() != null
                            && a.getStore().getBrand().getClient() != null
                        ? a.getStore().getBrand().getClient().getId()
                        : null)
            .filter(Objects::nonNull)
            .distinct()
            .count();
    long storesCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                        ? "s:" + a.getStore().getId()
                        : (a.getHotel() != null ? "h:" + a.getHotel().getId() : null))
            .filter(Objects::nonNull)
            .distinct()
            .count();

    return new AuditorUpcomingAggregates(clientsCount, auditsCount, todayCount, storesCount);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getUpcomingGroupedByClient(
      String email, String q, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and((root, query, cb) -> cb.greaterThan(root.get("auditDate"), LocalDate.now()));

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    return groupAuditsByClient(matchingAudits, q, pageable);
  }

  // --- RUNNING AUDITS RESOURCE ---

  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getRunningAudits(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      String status,
      Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and(
                (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now()));

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status.trim())) {
      if ("today".equalsIgnoreCase(status.trim())) {
        spec = spec.and((root, query, cb) -> cb.equal(root.get("auditDate"), LocalDate.now()));
      } else if ("overdue".equalsIgnoreCase(status.trim())) {
        spec = spec.and((root, query, cb) -> cb.lessThan(root.get("auditDate"), LocalDate.now()));
      } else if ("critical".equalsIgnoreCase(status.trim())
          || "critical_overdue".equalsIgnoreCase(status.trim())
          || "warning".equalsIgnoreCase(status.trim())) {
        spec =
            spec.and(
                (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now().minusDays(3)));
      }
    }

    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    return getAuditorAuditItemsPage(spec, identity, pageable);
  }



  @Transactional(readOnly = true)
  public AuditorRunningAggregates getRunningAggregates(
      String email, Long clientId, Long cityId, Long brandId, String q, DateRange dateRange) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and(
                (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now()));

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    long auditsCount = matchingAudits.size();
    long todayCount =
        matchingAudits.stream()
            .filter(
                a -> a.getScheduledDate() != null && a.getScheduledDate().isEqual(LocalDate.now()))
            .count();
    long criticalOverdueCount =
        matchingAudits.stream()
            .filter(
                a ->
                    a.getScheduledDate() != null
                        && !a.getScheduledDate().isAfter(LocalDate.now().minusDays(3)))
            .count();
    long clientsCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                            && a.getStore().getBrand() != null
                            && a.getStore().getBrand().getClient() != null
                        ? a.getStore().getBrand().getClient().getId()
                        : null)
            .filter(Objects::nonNull)
            .distinct()
            .count();
    long storesCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                        ? "s:" + a.getStore().getId()
                        : (a.getHotel() != null ? "h:" + a.getHotel().getId() : null))
            .filter(Objects::nonNull)
            .distinct()
            .count();

    return new AuditorRunningAggregates(
        clientsCount, auditsCount, todayCount, storesCount, criticalOverdueCount);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getRunningGroupedByClient(
      String email, String q, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec =
        spec.and(AuditSpecifications.isNotCompletedOrSubmitted())
            .and((root, query, cb) -> cb.isNull(root.get("cancelled")))
            .and((root, query, cb) -> cb.isNotNull(root.get("auditDate")))
            .and(
                (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now()));

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    return groupAuditsByClient(matchingAudits, q, pageable);
  }

  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getCompletedAudits(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      String billingStatus,
      Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isCompleted());

    if (billingStatus != null && !billingStatus.isBlank()) {
      spec = spec.and(AuditSpecifications.hasBillingStatus(billingStatus));
    }
    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }

    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    return getAuditorAuditItemsPage(spec, identity, pageable);
  }



  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getCompletedAudits(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      Pageable pageable) {
    return getCompletedAudits(email, clientId, cityId, brandId, q, dateRange, null, pageable);
  }

  @Transactional(readOnly = true)
  public AuditorCompletedAggregates getCompletedAggregates(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      String billingStatus) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isCompleted());

    if (billingStatus != null && !billingStatus.isBlank()) {
      spec = spec.and(AuditSpecifications.hasBillingStatus(billingStatus));
    }
    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    long auditsCount = matchingAudits.size();
    long totalStockCounted =
        matchingAudits.stream()
            .mapToLong(a -> a.getStockQty() != null ? a.getStockQty() : 0)
            .sum();
    long totalStockValueCounted =
        matchingAudits.stream()
            .mapToLong(a -> a.getStockValue() != null ? a.getStockValue() : 0)
            .sum();
    long clientsCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                            && a.getStore().getBrand() != null
                            && a.getStore().getBrand().getClient() != null
                        ? a.getStore().getBrand().getClient().getId()
                        : null)
            .filter(Objects::nonNull)
            .distinct()
            .count();

    List<Long> auditIds = matchingAudits.stream().map(Audit::getId).toList();
    long disputedAuditsCount = 0;
    if (!auditIds.isEmpty()) {
      disputedAuditsCount =
          billingRequestRepository.findByAnyAuditIdIn(auditIds).stream()
              .filter(b -> "DISPUTED".equalsIgnoreCase(b.getStatus()))
              .count();
    }

    return new AuditorCompletedAggregates(
        clientsCount, auditsCount, totalStockCounted, totalStockValueCounted, disputedAuditsCount);
  }

  @Transactional(readOnly = true)
  public AuditorCompletedAggregates getCompletedAggregates(
      String email, Long clientId, Long cityId, Long brandId, String q, DateRange dateRange) {
    return getCompletedAggregates(email, clientId, cityId, brandId, q, dateRange, null);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getCompletedGroupedByClient(
      String email, String q, String billingStatus, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isCompleted());

    if (billingStatus != null && !billingStatus.isBlank()) {
      spec = spec.and(AuditSpecifications.hasBillingStatus(billingStatus));
    }

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    return groupAuditsByClient(matchingAudits, q, pageable);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getCompletedGroupedByClient(
      String email, String q, Pageable pageable) {
    return getCompletedGroupedByClient(email, q, null, pageable);
  }

  @Transactional(readOnly = true)
  public Page<AuditorAuditItem> getInReviewAudits(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange,
      Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isInReview());

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }

    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    return getAuditorAuditItemsPage(spec, identity, pageable);
  }



  @Transactional(readOnly = true)
  public AuditorCompletedAggregates getInReviewAggregates(
      String email,
      Long clientId,
      Long cityId,
      Long brandId,
      String q,
      DateRange dateRange) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isInReview());

    if (clientId != null) {
      spec = spec.and(AuditSpecifications.hasClientId(clientId));
    }
    if (cityId != null) {
      spec = spec.and(AuditSpecifications.hasCityId(cityId));
    }
    if (brandId != null) {
      spec = spec.and(AuditSpecifications.hasBrandId(brandId));
    }
    if (dateRange != null) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (q != null && !q.isBlank()) {
      spec = spec.and(matchesAuditorSearch(q));
    }

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    long auditsCount = matchingAudits.size();
    long totalStockCounted =
        matchingAudits.stream()
            .mapToLong(a -> a.getStockQty() != null ? a.getStockQty() : 0)
            .sum();
    long totalStockValueCounted =
        matchingAudits.stream()
            .mapToLong(a -> a.getStockValue() != null ? a.getStockValue() : 0)
            .sum();
    long clientsCount =
        matchingAudits.stream()
            .map(
                a ->
                    a.getStore() != null
                            && a.getStore().getBrand() != null
                            && a.getStore().getBrand().getClient() != null
                        ? a.getStore().getBrand().getClient().getId()
                        : null)
            .filter(Objects::nonNull)
            .distinct()
            .count();

    return new AuditorCompletedAggregates(
        clientsCount, auditsCount, totalStockCounted, totalStockValueCounted, 0L);
  }

  @Transactional(readOnly = true)
  public Page<ClientListItem> getInReviewGroupedByClient(
      String email, String q, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Specification<Audit> spec =
        "EMPLOYEE".equals(identity.type())
            ? AuditSpecifications.hasEmployeeId(identity.id())
            : AuditSpecifications.hasVariableId(identity.id());

    spec = spec.and(AuditSpecifications.isInReview());

    List<Audit> matchingAudits = auditRepository.findAll(spec);
    return groupAuditsByClient(matchingAudits, q, pageable);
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

  private Page<AuditorAuditItem> getAuditorAuditItemsPage(
      Specification<Audit> spec, AuditorIdentity identity, Pageable pageable) {
    Page<Audit> auditsPage = auditRepository.findAll(spec, pageable);
    if (auditsPage.isEmpty()) {
      return Page.empty(pageable);
    }

    List<Audit> audits = auditsPage.getContent();
    Map<Long, List<AssignedEmployee>> empsByAudit =
        assignedEmpRepository.findByAuditIn(audits).stream()
            .filter(ae -> ae.getAudit() != null)
            .collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));

    Map<Long, List<AssignedAgent>> varsByAudit =
        assignedAgentRepository.findByAuditIn(audits).stream()
            .filter(av -> av.getAudit() != null)
            .collect(Collectors.groupingBy(av -> av.getAudit().getId()));

    List<Long> auditIds = audits.stream().map(Audit::getId).toList();
    Map<Long, BillingRequest> billingByAudit = new HashMap<>();
    if (!auditIds.isEmpty()) {
      for (BillingRequest b : billingRequestRepository.findByAnyAuditIdInWithItems(auditIds)) {
        if (b.getAudit() != null && b.getAudit().getId() != null) {
          billingByAudit.putIfAbsent(b.getAudit().getId(), b);
        }
        if (b.getAudits() != null) {
          for (Audit a : b.getAudits()) {
            if (a.getId() != null) {
              billingByAudit.putIfAbsent(a.getId(), b);
            }
          }
        }
      }
    }

    Map<Long, List<AuditSelfie>> selfiesByAudit =
        auditSelfieRepository.findByAuditIn(audits).stream()
            .filter(s -> s.getAudit() != null)
            .collect(Collectors.groupingBy(s -> s.getAudit().getId()));

    Map<Long, Long> qcMediaCountByAudit = new HashMap<>();
    Map<Long, Long> qcVideoCountByAudit = new HashMap<>();
    if (!auditIds.isEmpty()) {
      List<Object[]> qcCounts = auditQcMediaRepository.countByAuditIdsGroupedByMediaType(auditIds);
      for (Object[] r : qcCounts) {
        Long auditId = (Long) r[0];
        String mediaType = (String) r[1];
        long count = ((Number) r[2]).longValue();
        qcMediaCountByAudit.merge(auditId, count, Long::sum);
        if ("VIDEO".equalsIgnoreCase(mediaType)) {
          qcVideoCountByAudit.merge(auditId, count, Long::sum);
        }
      }
    }

    List<AuditorAuditItem> items =
        audits.stream()
            .map(
                a ->
                    toAuditorAuditItem(
                        a,
                        identity,
                        empsByAudit.getOrDefault(a.getId(), Collections.emptyList()),
                        varsByAudit.getOrDefault(a.getId(), Collections.emptyList()),
                        billingByAudit.get(a.getId()),
                        selfiesByAudit.getOrDefault(a.getId(), Collections.emptyList()),
                        qcMediaCountByAudit.getOrDefault(a.getId(), 0L),
                        qcVideoCountByAudit.getOrDefault(a.getId(), 0L)))
            .toList();

    return new PageImpl<>(items, pageable, auditsPage.getTotalElements());
  }

  @Transactional(readOnly = true)
  public AuditorAuditItem getAuditById(String email, Long auditId) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));

    boolean isAssigned =
        SecurityUtils.isCurrentUserPm()
            || SecurityUtils.isCurrentUserBusinessHead()
            || ("EMPLOYEE".equals(identity.type())
                ? emps.stream()
                    .anyMatch(
                        ae ->
                            ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
                : vars.stream()
                    .anyMatch(
                        av ->
                            av.getVariable() != null && av.getVariable().getId().equals(identity.id())));

    if (!isAssigned) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this audit");
    }

    BillingRequest billing = billingRequestRepository.findByAnyAuditIdWithItems(auditId).orElse(null);
    List<AuditSelfie> selfies = auditSelfieRepository.findByAuditOrderByCreatedAtAsc(audit);
    return toAuditorAuditItem(audit, identity, emps, vars, billing, selfies);
  }

  @Transactional(readOnly = true)
  public BillingRequestDto getBillingRequest(String email, Long auditId) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));

    boolean isAssigned =
        SecurityUtils.isCurrentUserPm()
            || SecurityUtils.isCurrentUserBusinessHead()
            || ("EMPLOYEE".equals(identity.type())
                ? emps.stream()
                    .anyMatch(
                        ae ->
                            ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
                : vars.stream()
                    .anyMatch(
                        av ->
                            av.getVariable() != null && av.getVariable().getId().equals(identity.id())));

    if (!isAssigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not assigned to this audit");
    }

    BillingRequest billing = billingRequestRepository.findByAnyAuditIdWithItems(auditId).orElse(null);
    return toBillingRequestDto(billing, audit);
  }

  private void assertAuditorAuthorizedForAudit(AuditorIdentity identity, Audit audit) {
    if (SecurityUtils.isCurrentUserPm() || SecurityUtils.isCurrentUserBusinessHead()) {
      return;
    }
    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));
    boolean isAssigned =
        "EMPLOYEE".equals(identity.type())
            ? emps.stream()
                .anyMatch(
                    ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
            : vars.stream()
                .anyMatch(
                    av -> av.getVariable() != null && av.getVariable().getId().equals(identity.id()));
    if (!isAssigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not authorized to submit billing for this audit");
    }
  }

  private void assertAuditorAuthorizedForBilling(AuditorIdentity identity, BillingRequest billing) {
    if (SecurityUtils.isCurrentUserPm() || SecurityUtils.isCurrentUserBusinessHead()) {
      return;
    }
    boolean ownerMatch =
        "EMPLOYEE".equals(identity.type())
            ? billing.getEmployee() != null && billing.getEmployee().getId().equals(identity.id())
            : billing.getVariable() != null && billing.getVariable().getId().equals(identity.id());
    if (ownerMatch) {
      return;
    }
    List<Audit> linked = resolveLinkedAudits(billing, billing.getAudit());
    for (Audit a : linked) {
      assertAuditorAuthorizedForAudit(identity, a);
    }
  }

  private List<Audit> resolveLinkedAudits(BillingRequest billing, Audit primaryAudit) {
    Map<Long, Audit> byId = new LinkedHashMap<>();
    if (billing != null && billing.getAudits() != null) {
      for (Audit a : billing.getAudits()) {
        if (a != null && a.getId() != null) {
          byId.putIfAbsent(a.getId(), a);
        }
      }
    }
    if (primaryAudit != null && primaryAudit.getId() != null) {
      byId.putIfAbsent(primaryAudit.getId(), primaryAudit);
    }
    return new ArrayList<>(byId.values());
  }

  private void syncPmApprovals(BillingRequest billing) {
    Map<Long, ProjectManager> distinctPms = new LinkedHashMap<>();
    for (Audit a : resolveLinkedAudits(billing, billing.getAudit())) {
      if (a.getProforma() != null && a.getProforma().getProjectManager() != null) {
        ProjectManager pm = a.getProforma().getProjectManager();
        if (pm.getId() != null) {
          distinctPms.putIfAbsent(pm.getId(), pm);
        }
      }
    }
    if (billing.getApprovals() == null) {
      billing.setApprovals(new ArrayList<>());
    }
    Set<Long> existingPmIds =
        billing.getApprovals().stream()
            .filter(ap -> ap.getProjectManager() != null && ap.getProjectManager().getId() != null)
            .map(ap -> ap.getProjectManager().getId())
            .collect(Collectors.toSet());
    for (ProjectManager pm : distinctPms.values()) {
      if (!existingPmIds.contains(pm.getId())) {
        BillingRequestApproval approval = new BillingRequestApproval();
        approval.setProjectManager(pm);
        approval.setStatus("PENDING");
        billing.addApproval(approval);
      }
    }
    if (billing.getProjectManager() == null && !distinctPms.isEmpty()) {
      billing.setProjectManager(distinctPms.values().iterator().next());
    }
  }

  private static String normalizeBillingCategory(String category, String expenseType) {
    String cat =
        category != null && !category.isBlank() ? category.toUpperCase().trim() : "OTHER";
    if ("OTHER".equals(cat) && "FOOD".equalsIgnoreCase(expenseType)) {
      return "FOOD";
    }
    if ("EXPENSE".equals(cat)) {
      return "OTHER";
    }
    return switch (cat) {
      case "TRAVEL", "FOOD", "ACCOMMODATION", "OTHER" -> cat;
      default -> "OTHER";
    };
  }

  private static int billingSectionOrder(String category) {
    return switch (category == null ? "OTHER" : category.toUpperCase()) {
      case "TRAVEL" -> 0;
      case "FOOD" -> 1;
      case "ACCOMMODATION" -> 2;
      default -> 3;
    };
  }

  private static String trimToNull(String val) {
    if (val == null) return null;
    String trimmed = val.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private void validateSubmitBillingItems(
      List<SubmitBillingRequest.SubmitBillingItem> items, List<MultipartFile> files) {
    if (items == null || items.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please add at least one bill to submit claim.");
    }
    int fileIdx = 0;
    for (int i = 0; i < items.size(); i++) {
      SubmitBillingRequest.SubmitBillingItem dto = items.get(i);
      if (dto == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid bill item.");
      }
      String cat = normalizeBillingCategory(dto.category(), dto.expenseType());
      String label = cat.charAt(0) + cat.substring(1).toLowerCase() + " bill #" + (i + 1);
      if (dto.billDate() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Please select a date for " + label + ".");
      }
      if (dto.amount() == null || dto.amount() <= 0) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Please enter a valid amount for " + label + ".");
      }
      if ("TRAVEL".equals(cat)) {
        if (trimToNull(dto.travelFrom()) == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Please enter From location for " + label + ".");
        }
        if (trimToNull(dto.travelTo()) == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Please enter To location for " + label + ".");
        }
        if (trimToNull(dto.vehicle()) == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Please select or enter Vehicle for " + label + ".");
        }
      }
      boolean hasUploadedFile = false;
      if (files != null && fileIdx < files.size()) {
        MultipartFile file = files.get(fileIdx++);
        hasUploadedFile = file != null && !file.isEmpty();
      }
      boolean billProvided = dto.billProvided() == null || Boolean.TRUE.equals(dto.billProvided());
      if (billProvided && trimToNull(dto.fileUrl()) == null && !hasUploadedFile) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Please attach the bill document for " + label + " or mark Bill provided as No.");
      }
    }
  }

  private void replaceBillingItems(
      BillingRequest billing,
      List<SubmitBillingRequest.SubmitBillingItem> items,
      List<MultipartFile> files)
      throws IOException {
    if (billing.getItems() == null) {
      billing.setItems(new ArrayList<>());
    } else {
      billing.getItems().clear();
    }

    int travelTotal = 0;
    int foodTotal = 0;
    int stayTotal = 0;
    int otherTotal = 0;
    int fileIdx = 0;

    if (items != null) {
      record PreparedItem(
          SubmitBillingRequest.SubmitBillingItem dto,
          String category,
          String fileUrl,
          String fileName,
          int originalIndex) {}

      List<PreparedItem> prepared = new ArrayList<>();
      for (int i = 0; i < items.size(); i++) {
        SubmitBillingRequest.SubmitBillingItem itemDto = items.get(i);
        if (itemDto == null) continue;
        String category = normalizeBillingCategory(itemDto.category(), itemDto.expenseType());
        String fileUrl = itemDto.fileUrl();
        String fileName = itemDto.fileName();
        if (files != null && fileIdx < files.size()) {
          MultipartFile file = files.get(fileIdx++);
          if (file != null && !file.isEmpty()) {
            fileUrl = storageService.upload(file, "billing-bills");
            fileName = file.getOriginalFilename();
          }
        }
        prepared.add(new PreparedItem(itemDto, category, fileUrl, fileName, i));
      }

      prepared.sort(
          Comparator.comparingInt((PreparedItem p) -> billingSectionOrder(p.category()))
              .thenComparing(
                  p -> p.dto().billDate(), Comparator.nullsLast(Comparator.naturalOrder()))
              .thenComparingInt(PreparedItem::originalIndex));

      Set<Long> allSharedIds = new LinkedHashSet<>();
      for (PreparedItem p : prepared) {
        if (Boolean.TRUE.equals(p.dto().sharedWithOthers())
            && p.dto().sharedAuditorIds() != null) {
          for (Long aid : p.dto().sharedAuditorIds()) {
            if (aid != null) allSharedIds.add(aid);
          }
        }
      }
      Map<Long, InternalAuditor> sharedAuditorMap = new HashMap<>();
      if (!allSharedIds.isEmpty()) {
        for (InternalAuditor ia : employeeRepository.findAllById(allSharedIds)) {
          if (ia != null && ia.getId() != null) {
            sharedAuditorMap.put(ia.getId(), ia);
          }
        }
      }

      for (PreparedItem p : prepared) {
        SubmitBillingRequest.SubmitBillingItem itemDto = p.dto();
        BillingItem item = new BillingItem();
        item.setBillingRequest(billing);
        item.setCategory(p.category());
        item.setExpenseType(
            itemDto.expenseType() != null && !itemDto.expenseType().isBlank()
                ? itemDto.expenseType().toUpperCase().trim()
                : p.category());
        int amt = itemDto.amount() != null ? Math.max(0, itemDto.amount()) : 0;
        item.setAmount(amt);
        item.setOriginalAmount(
            itemDto.originalAmount() != null ? itemDto.originalAmount() : amt);
        item.setAdvanceAmount(
            itemDto.advanceAmount() != null ? Math.max(0, itemDto.advanceAmount()) : null);
        boolean billProvided =
            itemDto.billProvided() == null || Boolean.TRUE.equals(itemDto.billProvided());
        item.setBillProvided(billProvided);
        boolean sharedWithOthers = Boolean.TRUE.equals(itemDto.sharedWithOthers());
        item.setSharedWithOthers(sharedWithOthers);
        List<InternalAuditor> sharedList = new ArrayList<>();
        if (sharedWithOthers && itemDto.sharedAuditorIds() != null) {
          Set<Long> seen = new LinkedHashSet<>();
          for (Long aid : itemDto.sharedAuditorIds()) {
            if (aid != null && seen.add(aid) && sharedAuditorMap.containsKey(aid)) {
              sharedList.add(sharedAuditorMap.get(aid));
            }
          }
        }
        item.setSharedAuditors(sharedList);
        item.setTravelFrom(trimToNull(itemDto.travelFrom()));
        item.setTravelTo(trimToNull(itemDto.travelTo()));
        item.setVehicle(trimToNull(itemDto.vehicle()));
        item.setFoodType(trimToNull(itemDto.foodType()));
        item.setAccommodationName(trimToNull(itemDto.accommodationName()));
        item.setAccommodationAddress(trimToNull(itemDto.accommodationAddress()));
        item.setProductService(trimToNull(itemDto.productService()));
        item.setPmStatus(itemDto.pmStatus());
        item.setPmAmount(itemDto.pmAmount());
        item.setPmNotes(itemDto.pmNotes());
        item.setAuditorNotes(trimToNull(itemDto.auditorNotes()));
        item.setBillDate(itemDto.billDate());
        item.setBillNumber(trimToNull(itemDto.billNumber()));
        item.setDescription(trimToNull(itemDto.description()));
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());

        if (billProvided) {
          item.setFileUrl(trimToNull(p.fileUrl()));
          item.setFileName(trimToNull(p.fileName()));
        } else {
          item.setFileUrl(null);
          item.setFileName(null);
        }
        billing.addItem(item);

        switch (p.category()) {
          case "TRAVEL" -> travelTotal += amt;
          case "FOOD" -> foodTotal += amt;
          case "ACCOMMODATION" -> stayTotal += amt;
          default -> otherTotal += amt;
        }
      }
    }

    billing.setTravelAmount(travelTotal);
    billing.setFoodAmount(foodTotal);
    billing.setAccommodationAmount(stayTotal);
    billing.setOtherAmount(otherTotal);
    billing.setTotalAmount(travelTotal + foodTotal + stayTotal + otherTotal);
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto createDraftBillingRequest(
      String email,
      List<Long> auditIds,
      String notes,
      List<SubmitBillingRequest.SubmitBillingItem> items)
      throws IOException {
    if (auditIds == null || auditIds.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one audit");
    }
    Set<Long> uniqueIds = new LinkedHashSet<>();
    for (Long aid : auditIds) {
      if (aid != null) uniqueIds.add(aid);
    }
    if (uniqueIds.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one audit");
    }

    AuditorIdentity identity = getAuditorIdentity(email);
    List<Audit> audits = new ArrayList<>();
    for (Long aid : uniqueIds) {
      Audit audit =
          auditRepository
              .findById(aid)
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + aid));
      assertAuditorAuthorizedForAudit(identity, audit);
      if (audit.getCompleted() == null
          || !"APPROVED".equalsIgnoreCase(audit.getCompleted().getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Billing can only be created for approved completed audits (Audit " + aid + ")");
      }
      audits.add(audit);
    }

    List<BillingRequest> existing = billingRequestRepository.findByAnyAuditIdIn(uniqueIds);
    if (!existing.isEmpty()) {
      boolean hasDraft = existing.stream().anyMatch(b -> "DRAFT".equalsIgnoreCase(b.getStatus()));
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          hasDraft
              ? "An audit has draft billing data"
              : "One or more selected audits already have a billing request");
    }

    LocalDateTime now = LocalDateTime.now();
    Audit primary = audits.get(0);
    BillingRequest billing = new BillingRequest();
    billing.setAudit(primary);
    billing.setStatus("DRAFT");
    billing.setNotes(notes);
    billing.setCreatedAt(now);
    billing.setLastInteractionAt(now);
    if ("EMPLOYEE".equals(identity.type())) {
      billing.setEmployee(employeeRepository.findById(identity.id()).orElse(null));
    } else {
      billing.setVariable(variableRepository.findById(identity.id()).orElse(null));
    }
    for (Audit a : audits) {
      billing.addAudit(a);
    }
    syncPmApprovals(billing);
    replaceBillingItems(billing, items, null);

    billing = billingRequestRepository.save(billing);
    log.info(
        "Draft billing request ID {} created for audits {} by '{}'",
        billing.getId(),
        uniqueIds,
        email);
    return toBillingRequestDto(billing, primary);
  }

  @Transactional(readOnly = true)
  public Page<BillingRequestDto> getInReviewBillingRequests(String email, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);
    List<String> inReviewStatuses = List.of("PENDING_APPROVAL", "DISPUTED", "REJECTED");
    List<BillingRequest> matching =
        "EMPLOYEE".equals(identity.type())
            ? billingRequestRepository.findByEmployeeIdAndStatusIn(identity.id(), inReviewStatuses)
            : billingRequestRepository.findByVariableIdAndStatusIn(identity.id(), inReviewStatuses);

    matching.sort(
        Comparator.comparing(
            (BillingRequest b) ->
                b.getLastInteractionAt() != null
                    ? b.getLastInteractionAt()
                    : (b.getSubmittedAt() != null ? b.getSubmittedAt() : b.getCreatedAt()),
            Comparator.nullsLast(Comparator.reverseOrder())));

    int total = matching.size();
    int start = (int) Math.min(pageable.getOffset(), total);
    int end = Math.min(start + pageable.getPageSize(), total);
    List<BillingRequestDto> content =
        matching.subList(start, end).stream()
            .map(b -> toBillingRequestDto(b, b.getAudit()))
            .toList();
    return new PageImpl<>(content, pageable, total);
  }

  @Transactional(readOnly = true)
  public Page<BillingRequestDto> getCompletedBillingRequests(String email, Pageable pageable) {
    AuditorIdentity identity = getAuditorIdentity(email);
    List<String> completedStatuses = List.of("APPROVED");
    List<BillingRequest> matching =
        "EMPLOYEE".equals(identity.type())
            ? billingRequestRepository.findByEmployeeIdAndStatusIn(identity.id(), completedStatuses)
            : billingRequestRepository.findByVariableIdAndStatusIn(identity.id(), completedStatuses);

    matching.sort(
        Comparator.comparing(
            BillingRequest::getApprovedAt,
            Comparator.nullsLast(Comparator.reverseOrder())));

    int total = matching.size();
    int start = (int) Math.min(pageable.getOffset(), total);
    int end = Math.min(start + pageable.getPageSize(), total);
    List<BillingRequestDto> content =
        matching.subList(start, end).stream()
            .map(b -> toBillingRequestDto(b, b.getAudit()))
            .toList();
    return new PageImpl<>(content, pageable, total);
  }

  @Transactional(readOnly = true)
  public BillingRequestDto getBillingRequestById(String email, Long billingId) {
    AuditorIdentity identity = getAuditorIdentity(email);
    BillingRequest billing =
        billingRequestRepository
            .findByIdWithItems(billingId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Billing request not found"));
    assertAuditorAuthorizedForBilling(identity, billing);
    return toBillingRequestDto(billing, billing.getAudit());
  }

  private boolean hasDraftContent(
      String notes, List<SubmitBillingRequest.SubmitBillingItem> items) {
    if (notes != null && !notes.isBlank()) {
      return true;
    }
    if (items != null) {
      for (SubmitBillingRequest.SubmitBillingItem item : items) {
        if (item == null) continue;
        boolean hasAmount = item.amount() != null && item.amount() > 0;
        boolean hasAdvance = item.advanceAmount() != null && item.advanceAmount() > 0;
        boolean hasFile = item.fileUrl() != null && !item.fileUrl().isBlank();
        boolean hasDesc = item.description() != null && !item.description().isBlank();
        boolean hasBillNum = item.billNumber() != null && !item.billNumber().isBlank();
        boolean hasBillDate = item.billDate() != null;
        boolean hasNotes = item.auditorNotes() != null && !item.auditorNotes().isBlank();
        boolean hasTravel =
            trimToNull(item.travelFrom()) != null
                || trimToNull(item.travelTo()) != null
                || trimToNull(item.vehicle()) != null;
        boolean hasFood = trimToNull(item.foodType()) != null;
        boolean hasStay =
            trimToNull(item.accommodationName()) != null
                || trimToNull(item.accommodationAddress()) != null;
        boolean hasOther = trimToNull(item.productService()) != null;
        boolean hasShared = Boolean.TRUE.equals(item.sharedWithOthers());
        if (hasAmount
            || hasAdvance
            || hasFile
            || hasDesc
            || hasBillNum
            || hasBillDate
            || hasNotes
            || hasTravel
            || hasFood
            || hasStay
            || hasOther
            || hasShared) {
          return true;
        }
      }
    }
    return false;
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto saveDraftBillingRequest(
      String email,
      Long billingId,
      String notes,
      List<SubmitBillingRequest.SubmitBillingItem> items)
      throws IOException {
    AuditorIdentity identity = getAuditorIdentity(email);
    BillingRequest billing =
        billingRequestRepository
            .findByIdWithItems(billingId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Billing request not found"));
    assertAuditorAuthorizedForBilling(identity, billing);
    if (!"DRAFT".equalsIgnoreCase(billing.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only draft billing requests can be saved as draft");
    }
    if (!hasDraftContent(notes, items)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Add at least one bill or remark before saving a draft");
    }
    billing.setNotes(notes);
    billing.setLastInteractionAt(LocalDateTime.now());
    syncPmApprovals(billing);
    replaceBillingItems(billing, items, null);
    billing = billingRequestRepository.save(billing);
    return toBillingRequestDto(billing, billing.getAudit());
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto submitBillingRequestById(
      String email,
      Long billingId,
      String notes,
      List<SubmitBillingRequest.SubmitBillingItem> items)
      throws IOException {
    AuditorIdentity identity = getAuditorIdentity(email);
    BillingRequest billing =
        billingRequestRepository
            .findByIdWithItems(billingId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Billing request not found"));
    assertAuditorAuthorizedForBilling(identity, billing);

    if ("PENDING_APPROVAL".equalsIgnoreCase(billing.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot update billing request while it is pending project manager review");
    }
    if ("APPROVED".equalsIgnoreCase(billing.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot update billing request that has already been approved");
    }
    if ("DISPUTED".equalsIgnoreCase(billing.getStatus())
        && "RESPONDED_BY_AUDITOR".equalsIgnoreCase(billing.getDisputeStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot update billing request while revised response is pending project manager review");
    }

    validateSubmitBillingItems(items, null);

    billing.setNotes(notes);
    LocalDateTime now = LocalDateTime.now();
    if ("DISPUTED".equalsIgnoreCase(billing.getStatus())) {
      billing.setStatus("DISPUTED");
      billing.setDisputeStatus("RESPONDED_BY_AUDITOR");
    } else {
      billing.setStatus("PENDING_APPROVAL");
      billing.setDisputeStatus(null);
      billing.setSubmittedAt(now);
    }
    if (billing.getSubmittedAt() == null) {
      billing.setSubmittedAt(now);
    }
    billing.setLastInteractionAt(now);
    syncPmApprovals(billing);
    replaceBillingItems(billing, items, null);
    billing = billingRequestRepository.save(billing);
    return toBillingRequestDto(billing, billing.getAudit());
  }

  @Transactional
  public void discardDraftBillingRequest(String email, Long billingId) {
    AuditorIdentity identity = getAuditorIdentity(email);
    BillingRequest billing =
        billingRequestRepository
            .findByIdWithItems(billingId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Billing request not found"));
    assertAuditorAuthorizedForBilling(identity, billing);
    if (!"DRAFT".equalsIgnoreCase(billing.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only draft billing requests can be discarded");
    }
    if (billing.getAudit() != null) {
      billing.getAudit().setBillingRequest(null);
    }
    if (billing.getAudits() != null) {
      for (Audit a : billing.getAudits()) {
        if (a != null
            && a.getBillingRequest() != null
            && billing.getId().equals(a.getBillingRequest().getId())) {
          a.setBillingRequest(null);
        }
      }
      billing.getAudits().clear();
    }
    billingRequestRepository.delete(billing);
    billingRequestRepository.flush();
    log.info("Draft billing request ID {} discarded by '{}'", billingId, email);
  }

  @Transactional(rollbackFor = Exception.class)
  public BillingRequestDto submitBillingRequest(
      String email,
      Long auditId,
      String notes,
      List<SubmitBillingRequest.SubmitBillingItem> items,
      List<MultipartFile> files)
      throws IOException {

    AuditorIdentity identity = getAuditorIdentity(email);

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));

    boolean isAssigned =
        SecurityUtils.isCurrentUserPm()
            || SecurityUtils.isCurrentUserBusinessHead()
            || ("EMPLOYEE".equals(identity.type())
                ? emps.stream()
                    .anyMatch(
                        ae ->
                            ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
                : vars.stream()
                    .anyMatch(
                        av ->
                            av.getVariable() != null && av.getVariable().getId().equals(identity.id())));

    if (!isAssigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not authorized to submit billing for this audit");
    }

    if (audit.getCompleted() == null
        || !"APPROVED".equalsIgnoreCase(audit.getCompleted().getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Billing can only be submitted for approved completed audits");
    }

    BillingRequest billing =
        billingRequestRepository
            .findByAnyAuditIdWithItems(auditId)
            .orElseGet(
                () -> {
                  BillingRequest br = new BillingRequest();
                  br.setAudit(audit);
                  br.addAudit(audit);
                  br.setCreatedAt(LocalDateTime.now());
                  return br;
                });
    billing.addAudit(audit);

    if (billing.getId() != null) {
      if ("PENDING_APPROVAL".equalsIgnoreCase(billing.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request while it is pending project manager review");
      }
      if ("APPROVED".equalsIgnoreCase(billing.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request that has already been approved");
      }
      if ("DISPUTED".equalsIgnoreCase(billing.getStatus())
          && "RESPONDED_BY_AUDITOR".equalsIgnoreCase(billing.getDisputeStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request while revised response is pending project manager review");
      }
    }

    if ("EMPLOYEE".equals(identity.type())) {
      billing.setEmployee(employeeRepository.findById(identity.id()).orElse(null));
    } else {
      billing.setVariable(variableRepository.findById(identity.id()).orElse(null));
    }

    if (audit.getProforma() != null && audit.getProforma().getProjectManager() != null) {
      billing.setProjectManager(audit.getProforma().getProjectManager());
    }
    syncPmApprovals(billing);

    validateSubmitBillingItems(items, files);

    billing.setNotes(notes);
    LocalDateTime now = LocalDateTime.now();
    if ("DISPUTED".equalsIgnoreCase(billing.getStatus())) {
      billing.setStatus("DISPUTED");
      billing.setDisputeStatus("RESPONDED_BY_AUDITOR");
    } else {
      billing.setStatus("PENDING_APPROVAL");
      billing.setDisputeStatus(null);
      billing.setSubmittedAt(now);
    }
    if (billing.getSubmittedAt() == null) {
      billing.setSubmittedAt(now);
    }
    billing.setLastInteractionAt(now);

    replaceBillingItems(billing, items, files);

    billing = billingRequestRepository.save(billing);
    log.info(
        "Billing claim ID {} submitted for audit ID {} by '{}' for amount ₹{}",
        billing.getId(),
        auditId,
        email,
        billing.getTotalAmount());

    return toBillingRequestDto(billing, audit);
  }

  @Transactional
  public BillingRequestDto submitNoClaim(String email, Long auditId, String notes) {
    AuditorIdentity identity = getAuditorIdentity(email);

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));

    boolean isAssigned =
        SecurityUtils.isCurrentUserPm()
            || SecurityUtils.isCurrentUserBusinessHead()
            || ("EMPLOYEE".equals(identity.type())
                ? emps.stream()
                    .anyMatch(
                        ae ->
                            ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
                : vars.stream()
                    .anyMatch(
                        av ->
                            av.getVariable() != null && av.getVariable().getId().equals(identity.id())));

    if (!isAssigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not authorized to submit billing for this audit");
    }

    if (audit.getCompleted() == null
        || !"APPROVED".equalsIgnoreCase(audit.getCompleted().getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Billing can only be submitted for approved completed audits");
    }

    BillingRequest billing =
        billingRequestRepository
            .findByAnyAuditIdWithItems(auditId)
            .orElseGet(
                () -> {
                  BillingRequest br = new BillingRequest();
                  br.setAudit(audit);
                  br.addAudit(audit);
                  br.setCreatedAt(LocalDateTime.now());
                  return br;
                });
    billing.addAudit(audit);

    if (billing.getId() != null) {
      if ("PENDING_APPROVAL".equalsIgnoreCase(billing.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request while it is pending project manager review");
      }
      if ("APPROVED".equalsIgnoreCase(billing.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request that has already been approved");
      }
      if ("DISPUTED".equalsIgnoreCase(billing.getStatus())
          && "RESPONDED_BY_AUDITOR".equalsIgnoreCase(billing.getDisputeStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot update billing request while revised response is pending project manager review");
      }
    }

    if ("EMPLOYEE".equals(identity.type())) {
      billing.setEmployee(employeeRepository.findById(identity.id()).orElse(null));
    } else {
      billing.setVariable(variableRepository.findById(identity.id()).orElse(null));
    }

    if (audit.getProforma() != null && audit.getProforma().getProjectManager() != null) {
      billing.setProjectManager(audit.getProforma().getProjectManager());
    }
    syncPmApprovals(billing);

    LocalDateTime now = LocalDateTime.now();
    billing.setStatus("APPROVED");
    billing.setDisputeStatus(null);
    billing.setRejectionReason(null);
    billing.setSubmittedAt(now);
    billing.setApprovedAt(now);
    billing.setLastInteractionAt(now);
    billing.setTravelAmount(0);
    billing.setAccommodationAmount(0);
    billing.setOtherAmount(0);
    billing.setTotalAmount(0);

    if (notes != null && !notes.isBlank()) {
      billing.setNotes(notes.trim());
    } else if (billing.getNotes() == null || billing.getNotes().isBlank()) {
      billing.setNotes("No reimbursements claimed by auditor");
    }

    if (billing.getItems() != null) {
      billing.getItems().clear();
    }

    billing = billingRequestRepository.save(billing);
    log.info(
        "Billing claim ID {} marked as NO CLAIM / APPROVED for audit ID {} by '{}'",
        billing.getId(),
        auditId,
        email);

    return toBillingRequestDto(billing, audit);
  }

  public BillingRequestDto toBillingRequestDto(BillingRequest billing, Audit audit) {
    Audit primaryAudit = audit != null ? audit : (billing != null ? billing.getAudit() : null);
    List<Audit> linkedAudits = resolveLinkedAudits(billing, primaryAudit);
    List<BillingRequestDto.AuditSummary> auditSummaries =
        linkedAudits.stream()
            .map(
                a -> {
                  var pm =
                      a.getProforma() != null ? a.getProforma().getProjectManager() : null;
                  var city = a.getEffectiveCity();
                  return new BillingRequestDto.AuditSummary(
                      a.getId(),
                      a.getEffectiveLocationName(),
                      a.getEffectiveLocationCode(),
                      a.getEffectiveClientName(),
                      a.getEffectiveBrandName(),
                      city != null ? city.getName() : null,
                      city != null ? city.getState() : null,
                      a.getEffectiveAddressText(),
                      a.getScheduledDate(),
                      pm != null ? pm.getName() : null,
                      pm != null ? pm.getPhoneNum() : null);
                })
            .toList();

    List<BillingRequestDto.PmApprovalSummary> pmApprovalSummaries =
        (billing != null && billing.getApprovals() != null)
            ? billing.getApprovals().stream()
                .filter(ap -> ap.getProjectManager() != null)
                .map(
                    ap ->
                        new BillingRequestDto.PmApprovalSummary(
                            ap.getProjectManager().getId(),
                            ap.getProjectManager().getName(),
                            ap.getProjectManager().getPhoneNum(),
                            ap.getStatus(),
                            ap.getApprovedAt()))
                .toList()
            : Collections.emptyList();

    String pmName =
        (primaryAudit != null
                && primaryAudit.getProforma() != null
                && primaryAudit.getProforma().getProjectManager() != null)
            ? primaryAudit.getProforma().getProjectManager().getName()
            : null;
    String storeName = primaryAudit != null ? primaryAudit.getEffectiveLocationName() : null;
    String storeCode = primaryAudit != null ? primaryAudit.getEffectiveLocationCode() : null;
    String clientName = primaryAudit != null ? primaryAudit.getEffectiveClientName() : null;
    String brandName = primaryAudit != null ? primaryAudit.getEffectiveBrandName() : null;
    String cityName =
        (primaryAudit != null && primaryAudit.getEffectiveCity() != null)
            ? primaryAudit.getEffectiveCity().getName()
            : null;
    Long primaryAuditId = primaryAudit != null ? primaryAudit.getId() : null;

    Map<Long, BillingRequestDto.AuditorSummary> assignedIaMap = new LinkedHashMap<>();
    if (!linkedAudits.isEmpty()) {
      List<AssignedEmployee> assignedEmps = assignedEmpRepository.findByAuditIn(linkedAudits);
      assignedEmps.stream()
          .map(AssignedEmployee::getEmployee)
          .filter(Objects::nonNull)
          .sorted(Comparator.comparing(ia -> ia.getName() != null ? ia.getName() : "", String.CASE_INSENSITIVE_ORDER))
          .forEach(
              ia ->
                  assignedIaMap.putIfAbsent(
                      ia.getId(),
                      new BillingRequestDto.AuditorSummary(
                          ia.getId(), ia.getName(), ia.getEmail())));
    }
    List<BillingRequestDto.AuditorSummary> assignedInternalAuditors =
        new ArrayList<>(assignedIaMap.values());

    if (billing == null) {
      return new BillingRequestDto(
          null,
          primaryAuditId,
          "NOT_SUBMITTED",
          null,
          0,
          0,
          0,
          0,
          0,
          null,
          null,
          null,
          null,
          null,
          null,
          Collections.emptyList(),
          null,
          pmName,
          storeName,
          storeCode,
          clientName,
          brandName,
          cityName,
          auditSummaries,
          pmApprovalSummaries,
          assignedInternalAuditors);
    }

    List<BillingItemDto> itemDtos =
        (billing.getItems() != null)
            ? billing.getItems().stream()
                .sorted(
                    Comparator.comparingInt(
                            (BillingItem i) ->
                                billingSectionOrder(
                                    normalizeBillingCategory(i.getCategory(), i.getExpenseType())))
                        .thenComparing(
                            BillingItem::getBillDate,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(
                            BillingItem::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(
                    i -> {
                      List<BillingItemDto.SharedAuditorSummary> sharedSummaries =
                          i.getSharedAuditors() != null
                              ? i.getSharedAuditors().stream()
                                  .filter(Objects::nonNull)
                                  .map(
                                      ia ->
                                          new BillingItemDto.SharedAuditorSummary(
                                              ia.getId(), ia.getName(), ia.getEmail()))
                                  .toList()
                              : Collections.emptyList();
                      List<Long> sharedIds =
                          sharedSummaries.stream()
                              .map(BillingItemDto.SharedAuditorSummary::id)
                              .filter(Objects::nonNull)
                              .toList();
                      return new BillingItemDto(
                          i.getId(),
                          normalizeBillingCategory(i.getCategory(), i.getExpenseType()),
                          i.getExpenseType(),
                          i.getAmount(),
                          i.getOriginalAmount() != null ? i.getOriginalAmount() : i.getAmount(),
                          i.getAdvanceAmount(),
                          i.getBillProvided() == null || Boolean.TRUE.equals(i.getBillProvided()),
                          Boolean.TRUE.equals(i.getSharedWithOthers()),
                          sharedIds,
                          sharedSummaries,
                          i.getTravelFrom(),
                          i.getTravelTo(),
                          i.getVehicle(),
                          i.getFoodType(),
                          i.getAccommodationName(),
                          i.getAccommodationAddress(),
                          i.getProductService(),
                          i.getPmStatus(),
                          i.getPmAmount(),
                          i.getPmNotes(),
                          i.getAuditorNotes(),
                          i.getBillDate(),
                          i.getBillNumber(),
                          i.getDescription(),
                          i.getFileUrl(),
                          i.getFileName());
                    })
                .toList()
            : Collections.emptyList();

    String auditorName =
        billing.getEmployee() != null
            ? billing.getEmployee().getName()
            : (billing.getVariable() != null ? billing.getVariable().getName() : null);

    String assignedPmName =
        billing.getProjectManager() != null
            ? billing.getProjectManager().getName()
            : pmName;

    return new BillingRequestDto(
        billing.getId(),
        primaryAuditId,
        billing.getStatus(),
        billing.getDisputeStatus(),
        billing.getTotalAmount(),
        billing.getTravelAmount(),
        billing.getFoodAmount() != null ? billing.getFoodAmount() : 0,
        billing.getAccommodationAmount(),
        billing.getOtherAmount(),
        billing.getNotes(),
        billing.getRejectionReason(),
        billing.getSubmittedAt(),
        billing.getApprovedAt(),
        billing.getDisputedAt(),
        billing.getLastInteractionAt(),
        itemDtos,
        auditorName,
        assignedPmName,
        storeName,
        storeCode,
        clientName,
        brandName,
        cityName,
        auditSummaries,
        pmApprovalSummaries,
        assignedInternalAuditors);
  }

  @Transactional(rollbackFor = Exception.class)
  public AuditorAuditItem completeAudit(
      String email,
      Long auditId,
      AuditorCompleteRequest request,
      MultipartFile signOffCopy,
      MultipartFile varianceReport)
      throws IOException {
    AuditorIdentity identity = getAuditorIdentity(email);

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));

    boolean isAssigned =
        SecurityUtils.isCurrentUserPm()
            || SecurityUtils.isCurrentUserBusinessHead()
            || ("EMPLOYEE".equals(identity.type())
                ? emps.stream()
                    .anyMatch(
                        ae ->
                            ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
                : vars.stream()
                    .anyMatch(
                        av ->
                            av.getVariable() != null && av.getVariable().getId().equals(identity.id())));

    if (!isAssigned) {
      log.warn(
          "Auditor '{}' (type: {}, ID: {}) attempted unauthorized completion for audit ID {}",
          email,
          identity.type(),
          identity.id(),
          auditId);
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You are not authorized to complete this audit");
    }

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot complete a cancelled audit");
    }

    if (audit.getCompleted() != null) {
      Completed existingCompleted = audit.getCompleted();
      if ("IN_REVIEW".equalsIgnoreCase(existingCompleted.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit has already been submitted and is currently in review");
      }
      if (!"REJECTED".equalsIgnoreCase(existingCompleted.getStatus())
          && !"DRAFT".equalsIgnoreCase(existingCompleted.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit has already been completed");
      }
      // If status is "REJECTED", allow re-submission
    }

    if (audit.getScheduledDate() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audits cannot be completed until the audit date and time has arrived");
    }

    if (audit.getScheduledDate().isAfter(LocalDate.now())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audits can only be completed on or after the scheduled date");
    }

    if (audit.getScheduledDate().isEqual(LocalDate.now())
        && audit.getTimeFrom() != null
        && LocalTime.now().isBefore(audit.getTimeFrom())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audits cannot be completed until the audit scheduled start time has arrived");
    }

    long checkInCount = auditSelfieRepository.countByAuditIdAndType(auditId, "CHECKIN");
    long checkOutCount = auditSelfieRepository.countByAuditIdAndType(auditId, "CHECKOUT");

    // Only fallback if this audit has no records in audit_selfies at all (legacy records)
    long totalSelfies = auditSelfieRepository.countByAuditId(auditId);
    if (totalSelfies == 0) {
      if (checkInCount == 0) {
        checkInCount =
            emps.stream().filter(ae -> ae.getReachedSelfieUrl() != null).count()
                + vars.stream().filter(av -> av.getReachedSelfieUrl() != null).count();
      }
      if (checkOutCount == 0) {
        checkOutCount =
            emps.stream().filter(ae -> ae.getLeavingSelfieUrl() != null).count()
                + vars.stream().filter(av -> av.getLeavingSelfieUrl() != null).count();
      }
    }

    boolean isPm = SecurityUtils.isCurrentUserPm()
        || SecurityUtils.isCurrentUserBusinessHead();
    boolean isAuditor = !isPm;

    if (isAuditor) {
      if (checkInCount < 1 || checkOutCount < 1) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "At least one check-in selfie and one check-out selfie must be uploaded by the auditors before submitting the audit report");
      }

      long qcMediaCount = auditQcMediaRepository.countByAuditId(auditId);
      if (qcMediaCount < 1) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "At least one quality check media file (QC image or QC video) must be uploaded by the auditors before submitting the audit report");
      }

      boolean hasSignOff = (signOffCopy != null && !signOffCopy.isEmpty())
          || (request != null && request.signOffCopyUrl() != null && !request.signOffCopyUrl().isBlank())
          || (audit.getCompleted() != null && audit.getCompleted().getSignOffCopyUrl() != null && !audit.getCompleted().getSignOffCopyUrl().isBlank());
      if (!hasSignOff) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Sign-off copy document is required to submit audit report");
      }

      boolean hasVariance = (varianceReport != null && !varianceReport.isEmpty())
          || (request != null && request.varianceReportUrl() != null && !request.varianceReportUrl().isBlank())
          || (audit.getCompleted() != null && audit.getCompleted().getVarianceReportUrl() != null && !audit.getCompleted().getVarianceReportUrl().isBlank());
      if (!hasVariance) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Variance report document is required to submit audit report");
      }
    }

    Completed completed = audit.getCompleted() != null ? audit.getCompleted() : new Completed();
    if (request != null && request.notes() != null) {
      completed.setNotes(request.notes());
    }
    completed.setStatus("IN_REVIEW");
    completed.setSubmittedAt(LocalDateTime.now());
    completed.setApprovedAt(null);
    completed.setApprovedBy(null);
    completed.setApprovedByEmail(null);
    completed.setApprovedByName(null);
    completed.setApprovedById(null);
    completed.setRejectionReason(null);
    completed.setRejectedAt(null);
    completed.setRejectedById(null);
    completed.setRejectedByEmail(null);
    completed.setRejectedByName(null);
    completed.setRejectedBy(null);

    String oldSignOffUrl = completed.getSignOffCopyUrl();
    if (signOffCopy != null && !signOffCopy.isEmpty()) {
      String signOffUrl = storageService.upload(signOffCopy, "sign-offs");
      completed.setSignOffCopyUrl(signOffUrl);
      completed.setSignOffCopyUploadedAt(LocalDateTime.now());
      completed.setSignOffCopyUploadedByAuditor(isAuditor);
      storageService.deleteIfReplaced(oldSignOffUrl, signOffUrl);
    } else if (request.signOffCopyUrl() != null && !request.signOffCopyUrl().isBlank()) {
      completed.setSignOffCopyUrl(request.signOffCopyUrl());
      completed.setSignOffCopyUploadedAt(LocalDateTime.now());
      completed.setSignOffCopyUploadedByAuditor(isAuditor);
      storageService.deleteIfReplaced(oldSignOffUrl, request.signOffCopyUrl());
    }

    String oldVarianceUrl = completed.getVarianceReportUrl();
    if (varianceReport != null && !varianceReport.isEmpty()) {
      String varianceUrl = storageService.upload(varianceReport, "variance-reports");
      completed.setVarianceReportUrl(varianceUrl);
      completed.setVarianceReportUploadedAt(LocalDateTime.now());
      completed.setVarianceReportUploadedByAuditor(isAuditor);
      storageService.deleteIfReplaced(oldVarianceUrl, varianceUrl);
    } else if (request.varianceReportUrl() != null && !request.varianceReportUrl().isBlank()) {
      completed.setVarianceReportUrl(request.varianceReportUrl());
      completed.setVarianceReportUploadedAt(LocalDateTime.now());
      completed.setVarianceReportUploadedByAuditor(isAuditor);
      storageService.deleteIfReplaced(oldVarianceUrl, request.varianceReportUrl());
    }

    completed = completedRepository.save(completed);

    audit.setCompleted(completed);
    audit = auditRepository.save(audit);
    log.info(
        "Audit ID {} submitted for review (IN_REVIEW) by auditor '{}' (type: {}, ID: {}), signOffUrl={}, varianceReportUrl={}",
        auditId,
        email,
        identity.type(),
        identity.id(),
        completed.getSignOffCopyUrl(),
        completed.getVarianceReportUrl());

    return toAuditorAuditItem(
        audit,
        identity,
        emps,
        vars,
        null,
        auditSelfieRepository.findByAuditOrderByCreatedAtAsc(audit));
  }

  @Transactional(rollbackFor = Exception.class)
  public AuditorAuditItem completeAudit(
      String email, Long auditId, AuditorCompleteRequest request, MultipartFile signOffCopy)
      throws IOException {
    return completeAudit(email, auditId, request, signOffCopy, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public AuditorAuditItem completeAudit(
      String email, Long auditId, AuditorCompleteRequest request) {
    try {
      return completeAudit(email, auditId, request, null, null);
    } catch (IOException e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Failed to upload sign-off copy", e);
    }
  }

  @Transactional(rollbackFor = Exception.class)
  public AuditorAuditItem updatePhysicalStock(String email, Long auditId, Integer qty, Double val) {
    throw new ResponseStatusException(
        HttpStatus.FORBIDDEN,
        "Physical stock quantity and value can only be provided by the Project Manager");
  }

  private AuditorAuditItem toAuditorAuditItem(
      Audit audit,
      AuditorIdentity currentIdentity,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedVars,
      BillingRequest billingRequest) {
    return toAuditorAuditItem(audit, currentIdentity, assignedEmps, assignedVars, billingRequest, null);
  }

  private AuditorAuditItem toAuditorAuditItem(
      Audit audit,
      AuditorIdentity currentIdentity,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedVars,
      BillingRequest billingRequest,
      List<AuditSelfie> selfies) {
    long qcMediaCount = auditQcMediaRepository.countByAuditId(audit.getId());
    long qcVideoCount = auditQcMediaRepository.countByAuditIdAndMediaType(audit.getId(), "VIDEO");
    return toAuditorAuditItem(
        audit,
        currentIdentity,
        assignedEmps,
        assignedVars,
        billingRequest,
        selfies,
        qcMediaCount,
        qcVideoCount);
  }

  private AuditorAuditItem toAuditorAuditItem(
      Audit audit,
      AuditorIdentity currentIdentity,
      List<AssignedEmployee> assignedEmps,
      List<AssignedAgent> assignedVars,
      BillingRequest billingRequest,
      List<AuditSelfie> selfies,
      long qcMediaCount,
      long qcVideoCount) {

    String status = null;
    if (audit.getCompleted() != null) {
      if ("APPROVED".equalsIgnoreCase(audit.getCompleted().getStatus())
          && audit.getCompleted().getApprovedAt() != null) {
        status = "COMPLETED";
      } else if ("IN_REVIEW".equalsIgnoreCase(audit.getCompleted().getStatus())
          || "REJECTED".equalsIgnoreCase(audit.getCompleted().getStatus())) {
        status = "IN_REVIEW";
      }
    }
    if (status == null) {
      if (audit.getCancelled() != null) {
        status = "CANCELLED";
      } else if (audit.getScheduledDate() != null) {
        status = audit.getScheduledDate().isEqual(LocalDate.now()) ? "TODAY" : "PENDING";
      } else {
        status = "PENDING";
      }
    }

    AuditorAuditItem.PmSummary pmSummary = null;
    String proformaNumber = null;
    if (audit.getProforma() != null) {
      proformaNumber = audit.getProforma().getNumber();
      if (audit.getProforma().getProjectManager() != null) {
        var pm = audit.getProforma().getProjectManager();
        pmSummary =
            new AuditorAuditItem.PmSummary(pm.getId(), pm.getName(), pm.getEmail(), pm.getPhoneNum());
      }
    }

    String currentReachedSelfieUrl = null;
    LocalDateTime currentReachedAt = null;
    String currentLeavingSelfieUrl = null;
    LocalDateTime currentLeavingAt = null;

    List<AuditorAuditItem.CoAuditorSummary> coAuditors = new ArrayList<>();
    for (AssignedEmployee ae : assignedEmps) {
      if (ae.getEmployee() != null) {
        boolean isCurrent =
            "EMPLOYEE".equals(currentIdentity.type())
                && ae.getEmployee().getId().equals(currentIdentity.id());
        if (isCurrent) {
          currentReachedSelfieUrl = ae.getReachedSelfieUrl();
          currentReachedAt = ae.getReachedAt();
          currentLeavingSelfieUrl = ae.getLeavingSelfieUrl();
          currentLeavingAt = ae.getLeavingAt();
        }
        coAuditors.add(
            new AuditorAuditItem.CoAuditorSummary(
                ae.getEmployee().getId(),
                ae.getEmployee().getName(),
                ae.getEmployee().getPhoneNum(),
                "EMPLOYEE",
                isCurrent,
                ae.getReachedSelfieUrl(),
                ae.getReachedAt(),
                ae.getLeavingSelfieUrl(),
                ae.getLeavingAt()));
      }
    }

    for (AssignedAgent av : assignedVars) {
      if (av.getVariable() != null) {
        boolean isCurrent =
            "VARIABLE".equals(currentIdentity.type())
                && av.getVariable().getId().equals(currentIdentity.id());
        if (isCurrent) {
          currentReachedSelfieUrl = av.getReachedSelfieUrl();
          currentReachedAt = av.getReachedAt();
          currentLeavingSelfieUrl = av.getLeavingSelfieUrl();
          currentLeavingAt = av.getLeavingAt();
        }
        coAuditors.add(
            new AuditorAuditItem.CoAuditorSummary(
                av.getVariable().getId(),
                av.getVariable().getName(),
                av.getVariable().getPhoneNum(),
                "VARIABLE",
                isCurrent,
                av.getReachedSelfieUrl(),
                av.getReachedAt(),
                av.getLeavingSelfieUrl(),
                av.getLeavingAt()));
      }
    }

    BillingSummary billingSummary = null;
    if (billingRequest != null) {
      int disputedCount = 0;
      if (billingRequest.getItems() != null) {
        disputedCount =
            (int)
                billingRequest.getItems().stream()
                    .filter(
                        i ->
                            i.getPmStatus() != null
                                && ("INVALID".equalsIgnoreCase(i.getPmStatus())
                                    || "AMOUNT_DISPUTED".equalsIgnoreCase(i.getPmStatus())))
                    .count();
      }
      billingSummary =
          new BillingSummary(
              billingRequest.getId(),
              billingRequest.getStatus(),
              billingRequest.getDisputeStatus(),
              billingRequest.getTotalAmount(),
              billingRequest.getTravelAmount(),
              billingRequest.getAccommodationAmount(),
              billingRequest.getOtherAmount(),
              billingRequest.getNotes(),
              billingRequest.getSubmittedAt(),
              billingRequest.getApprovedAt(),
              billingRequest.getDisputedAt(),
              billingRequest.getLastInteractionAt(),
              billingRequest.getItems() != null ? billingRequest.getItems().size() : 0,
              disputedCount,
              billingRequest.getRejectionReason());
    }

    long checkInCount = 0;
    long checkOutCount = 0;
    if (selfies != null && !selfies.isEmpty()) {
      checkInCount = selfies.stream().filter(s -> "CHECKIN".equalsIgnoreCase(s.getType())).count();
      checkOutCount = selfies.stream().filter(s -> "CHECKOUT".equalsIgnoreCase(s.getType())).count();
    } else {
      checkInCount = assignedEmps.stream().filter(ae -> ae.getReachedSelfieUrl() != null).count()
          + assignedVars.stream().filter(av -> av.getReachedSelfieUrl() != null).count();
      checkOutCount = assignedEmps.stream().filter(ae -> ae.getLeavingSelfieUrl() != null).count()
          + assignedVars.stream().filter(av -> av.getLeavingSelfieUrl() != null).count();
    }

    boolean hasCheckIn = checkInCount > 0;
    boolean hasCheckOut = checkOutCount > 0;

    if (!hasCheckIn) {
      currentReachedSelfieUrl = null;
      currentReachedAt = null;
    }
    if (!hasCheckOut) {
      currentLeavingSelfieUrl = null;
      currentLeavingAt = null;
    }

    List<AuditorAuditItem.CoAuditorSummary> sanitizedCoAuditors = new ArrayList<>();
    for (AuditorAuditItem.CoAuditorSummary ca : coAuditors) {
      String reached = hasCheckIn ? ca.reachedSelfieUrl() : null;
      LocalDateTime reachedAt = hasCheckIn ? ca.reachedAt() : null;
      String leaving = hasCheckOut ? ca.leavingSelfieUrl() : null;
      LocalDateTime leavingAt = hasCheckOut ? ca.leavingAt() : null;
      sanitizedCoAuditors.add(
          new AuditorAuditItem.CoAuditorSummary(
              ca.id(),
              ca.name(),
              ca.phoneNum(),
              ca.type(),
              ca.isCurrent(),
              reached,
              reachedAt,
              leaving,
              leavingAt));
    }

    boolean hasQcMedia = qcMediaCount > 0;

    Vendor primaryVendor = assignedVars.stream()
        .map(AssignedAgent::getVariable)
        .filter(java.util.Objects::nonNull)
        .map(com.adjectus.auditops.vendor.Variable::getVendor)
        .filter(java.util.Objects::nonNull)
        .findFirst()
        .orElse(null);

    return new AuditorAuditItem(
        audit.getId(),
        status,
        audit.getStockQty(),
        audit.getStockValue(),
        audit.getScheduledDate(),
        audit.getTimeFrom(),
        audit.getTimeTo(),
        audit.getAssignedAt(),
        audit.getStore(),
        primaryVendor,
        pmSummary,
        proformaNumber,
        sanitizedCoAuditors,
        audit.getCompleted(),
        audit.getCancelled(),
        billingSummary,
        currentReachedSelfieUrl,
        currentReachedAt,
        currentLeavingSelfieUrl,
        currentLeavingAt,
        hasCheckIn,
        hasCheckOut,
        (int) checkInCount,
        (int) checkOutCount,
        hasQcMedia,
        (int) qcMediaCount,
        (int) qcVideoCount,
        audit.getPhysicalStockQty(),
        audit.getPhysicalStockValue(),
        audit.getHotel());
  }

  private boolean isManagerOrAdmin(String email) {
    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getAuthorities() != null) {
      return auth.getAuthorities().stream()
          .anyMatch(a -> "ROLE_PROJECT_MANAGER".equals(a.getAuthority())
                      || "ROLE_BUSINESS_HEAD".equals(a.getAuthority())
                      || "ROLE_ADMIN".equals(a.getAuthority()));
    }
    return false;
  }

  public byte[] getVarianceReportFile(Long auditId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));
    if (audit.getCompleted() == null || audit.getCompleted().getVarianceReportUrl() == null) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Variance report not found for this audit");
    }
    return storageService.download(audit.getCompleted().getVarianceReportUrl());
  }

  public byte[] getSignOffCopyFile(Long auditId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));
    if (audit.getCompleted() == null || audit.getCompleted().getSignOffCopyUrl() == null) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Sign-off copy not found for this audit");
    }
    return storageService.download(audit.getCompleted().getSignOffCopyUrl());
  }

  public String getVarianceReportPresignedUrl(Long auditId) {
    Audit audit = auditRepository.findById(auditId).orElse(null);
    if (audit == null || audit.getCompleted() == null || audit.getCompleted().getVarianceReportUrl() == null) {
      return null;
    }
    return storageService.generatePresignedUrl(audit.getCompleted().getVarianceReportUrl(), Duration.ofHours(2));
  }

  public String getSignOffCopyPresignedUrl(Long auditId) {
    Audit audit = auditRepository.findById(auditId).orElse(null);
    if (audit == null || audit.getCompleted() == null || audit.getCompleted().getSignOffCopyUrl() == null) {
      return null;
    }
    return storageService.generatePresignedUrl(audit.getCompleted().getSignOffCopyUrl(), Duration.ofHours(2));
  }

  @Transactional(readOnly = true)
  public AuditSelfiesResponse getSelfies(String email, Long auditId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    if (!isManagerOrAdmin(email)) {
      if (email == null || email.isBlank()) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
      }
      AuditorIdentity identity = getAuditorIdentity(email);
      verifyAuditorAssigned(identity, audit);
    }

    List<AuditSelfie> allSelfies = auditSelfieRepository.findByAuditOrderByCreatedAtAsc(audit);

    List<AuditSelfieDto> checkInSelfies =
        allSelfies.stream()
            .filter(s -> "CHECKIN".equalsIgnoreCase(s.getType()))
            .map(s -> toAuditSelfieDto(s, email))
            .toList();

    List<AuditSelfieDto> checkOutSelfies =
        allSelfies.stream()
            .filter(s -> "CHECKOUT".equalsIgnoreCase(s.getType()))
            .map(s -> toAuditSelfieDto(s, email))
            .toList();

    boolean hasCheckIn = !checkInSelfies.isEmpty();
    boolean hasCheckOut = !checkOutSelfies.isEmpty();
    boolean canComplete = hasCheckIn && hasCheckOut;

    String storeName = audit.getEffectiveLocationName();
    String storeCode = audit.getEffectiveLocationCode();
    String cityName = audit.getEffectiveCity() != null ? audit.getEffectiveCity().getName() : null;
    String brandName = audit.getEffectiveBrandName();
    String clientName = audit.getEffectiveClientName();
    String shift =
        audit.getStore() != null && audit.getStore().getShift() != null
            ? audit.getStore().getShift().name()
            : null;

    return new AuditSelfiesResponse(
        audit.getId(),
        storeName,
        storeCode,
        cityName,
        brandName,
        clientName,
        audit.getScheduledDate(),
        shift,
        checkInSelfies,
        checkOutSelfies,
        hasCheckIn,
        hasCheckOut,
        canComplete,
        checkInSelfies.size(),
        checkOutSelfies.size(),
        5);
  }

  @Transactional
  public Map<String, Object> uploadSelfie(
      String email, Long auditId, String type, MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
    }
    String cleanType = type != null ? type.trim().toLowerCase() : "";
    String normalizedType;
    if ("reached".equals(cleanType) || "checkin".equals(cleanType) || "check-in".equals(cleanType)) {
      normalizedType = "CHECKIN";
    } else if ("leaving".equals(cleanType) || "checkout".equals(cleanType) || "check-out".equals(cleanType)) {
      normalizedType = "CHECKOUT";
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid selfie type. Must be 'check-in' or 'check-out'");
    }

    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    AuditorIdentity identity = getAuditorIdentity(email);
    verifyAuditorAssigned(identity, audit);

    long existingCount = auditSelfieRepository.countByAuditIdAndType(auditId, normalizedType);
    if (existingCount >= 5) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Maximum 5 "
              + ("CHECKIN".equals(normalizedType) ? "check-in" : "check-out")
              + " selfies allowed for this audit");
    }

    String selfieUrl;
    try {
      selfieUrl = storageService.upload(file, "selfies");
    } catch (Exception e) {
      log.error("Failed to upload selfie", e);
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Failed to upload selfie");
    }

    String uploaderType = identity.type();
    if (SecurityUtils.isCurrentUserPm()) {
      uploaderType = "PM";
    }

    AuditSelfie selfie =
        new AuditSelfie(
            audit,
            normalizedType,
            selfieUrl,
            uploaderType,
            identity.id(),
            identity.name(),
            identity.email());
    selfie = auditSelfieRepository.save(selfie);

    LocalDateTime now = selfie.getCreatedAt();
    String reachedUrl = null;
    LocalDateTime reachedAt = null;
    String leavingUrl = null;
    LocalDateTime leavingAt = null;

    if ("EMPLOYEE".equals(identity.type())) {
      List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
      AssignedEmployee target =
          emps.stream()
              .filter(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()))
              .findFirst()
              .orElse(null);
      if (target != null) {
        if ("CHECKIN".equals(normalizedType)) {
          target.setReachedSelfieUrl(selfieUrl);
          target.setReachedAt(now);
        } else {
          target.setLeavingSelfieUrl(selfieUrl);
          target.setLeavingAt(now);
        }
        assignedEmpRepository.save(target);
        reachedUrl = target.getReachedSelfieUrl();
        reachedAt = target.getReachedAt();
        leavingUrl = target.getLeavingSelfieUrl();
        leavingAt = target.getLeavingAt();
      }
    } else if ("VARIABLE".equals(identity.type())) {
      List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));
      AssignedAgent target =
          vars.stream()
              .filter(av -> av.getVariable() != null && av.getVariable().getId().equals(identity.id()))
              .findFirst()
              .orElse(null);
      if (target != null) {
        if ("CHECKIN".equals(normalizedType)) {
          target.setReachedSelfieUrl(selfieUrl);
          target.setReachedAt(now);
        } else {
          target.setLeavingSelfieUrl(selfieUrl);
          target.setLeavingAt(now);
        }
        assignedAgentRepository.save(target);
        reachedUrl = target.getReachedSelfieUrl();
        reachedAt = target.getReachedAt();
        leavingUrl = target.getLeavingSelfieUrl();
        leavingAt = target.getLeavingAt();
      }
    }

    String displayUrl = resolveSelfieDisplayUrl(auditId, selfie.getId(), selfieUrl);
    Map<String, Object> resp = new java.util.HashMap<>();
    resp.put("id", selfie.getId());
    resp.put("auditId", auditId);
    resp.put("type", normalizedType.toLowerCase());
    resp.put("selfieUrl", displayUrl);
    resp.put("rawSelfieUrl", selfieUrl);
    resp.put("timestamp", now);
    resp.put("uploaderEmail", email);
    resp.put("isOwner", true);
    resp.put(
        "reachedSelfieUrl",
        reachedUrl != null
            ? resolveSelfieDisplayUrl(auditId, selfie.getId(), reachedUrl)
            : displayUrl);
    resp.put("reachedAt", reachedAt != null ? reachedAt : now);
    resp.put(
        "leavingSelfieUrl",
        leavingUrl != null
            ? resolveSelfieDisplayUrl(auditId, selfie.getId(), leavingUrl)
            : null);
    resp.put("leavingAt", leavingAt);
    return resp;
  }

  @Transactional
  public void deleteSelfie(String email, Long auditId, Long selfieId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    AuditorIdentity identity = getAuditorIdentity(email);
    verifyAuditorAssigned(identity, audit);

    AuditSelfie selfie =
        auditSelfieRepository
            .findById(selfieId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selfie not found"));

    if (selfie.getAudit() == null || !selfie.getAudit().getId().equals(auditId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selfie does not belong to this audit");
    }

    if (!SecurityUtils.isCurrentUserPm()
        && !SecurityUtils.isCurrentUserBusinessHead()
        && !selfie.getUploaderEmail().equalsIgnoreCase(email.trim())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You can only delete your own selfies");
    }

    String type = selfie.getType();
    String uploaderType = selfie.getUploaderType();
    Long uploaderId = selfie.getUploaderId();
    String deletedUrl = selfie.getSelfieUrl();

    auditSelfieRepository.delete(selfie);
    auditSelfieRepository.flush();

    // Query remaining selfies of this type for this uploader and audit
    List<AuditSelfie> remaining =
        auditSelfieRepository.findByAuditIdAndTypeOrderByCreatedAtAsc(auditId, type).stream()
            .filter(
                s ->
                    uploaderType.equalsIgnoreCase(s.getUploaderType())
                        && uploaderId.equals(s.getUploaderId()))
            .toList();

    AuditSelfie latestRemaining = remaining.isEmpty() ? null : remaining.get(remaining.size() - 1);
    String newUrl = latestRemaining != null ? latestRemaining.getSelfieUrl() : null;
    LocalDateTime newAt = latestRemaining != null ? latestRemaining.getCreatedAt() : null;

    if ("EMPLOYEE".equalsIgnoreCase(uploaderType)) {
      List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(audit));
      for (AssignedEmployee ae : emps) {
        boolean isUploader =
            ae.getEmployee() != null && ae.getEmployee().getId().equals(uploaderId);
        boolean changed = false;
        if (isUploader) {
          if ("CHECKIN".equalsIgnoreCase(type)) {
            ae.setReachedSelfieUrl(newUrl);
            ae.setReachedAt(newAt);
            changed = true;
          } else {
            ae.setLeavingSelfieUrl(newUrl);
            ae.setLeavingAt(newAt);
            changed = true;
          }
        } else {
          if (deletedUrl != null && deletedUrl.equals(ae.getReachedSelfieUrl())) {
            ae.setReachedSelfieUrl(null);
            ae.setReachedAt(null);
            changed = true;
          }
          if (deletedUrl != null && deletedUrl.equals(ae.getLeavingSelfieUrl())) {
            ae.setLeavingSelfieUrl(null);
            ae.setLeavingAt(null);
            changed = true;
          }
        }
        if (changed) {
          assignedEmpRepository.save(ae);
        }
      }
    } else if ("VARIABLE".equalsIgnoreCase(uploaderType)) {
      List<AssignedAgent> vars = assignedAgentRepository.findByAuditIn(List.of(audit));
      for (AssignedAgent av : vars) {
        boolean isUploader =
            av.getVariable() != null && av.getVariable().getId().equals(uploaderId);
        boolean changed = false;
        if (isUploader) {
          if ("CHECKIN".equalsIgnoreCase(type)) {
            av.setReachedSelfieUrl(newUrl);
            av.setReachedAt(newAt);
            changed = true;
          } else {
            av.setLeavingSelfieUrl(newUrl);
            av.setLeavingAt(newAt);
            changed = true;
          }
        } else {
          if (deletedUrl != null && deletedUrl.equals(av.getReachedSelfieUrl())) {
            av.setReachedSelfieUrl(null);
            av.setReachedAt(null);
            changed = true;
          }
          if (deletedUrl != null && deletedUrl.equals(av.getLeavingSelfieUrl())) {
            av.setLeavingSelfieUrl(null);
            av.setLeavingAt(null);
            changed = true;
          }
        }
        if (changed) {
          assignedAgentRepository.save(av);
        }
      }
    }

    try {
      storageService.delete(deletedUrl);
    } catch (Exception e) {
      log.warn("Could not delete selfie file from storage: {}", e.getMessage());
    }
  }

  public String resolveSelfieDisplayUrl(Long auditId, Long selfieId, String rawUrl) {
    if (rawUrl == null || rawUrl.isBlank()) {
      return null;
    }
    String presigned = storageService.generatePresignedUrl(rawUrl, Duration.ofHours(24));
    if (presigned != null && !presigned.isBlank()) {
      return presigned;
    }
    if (auditId != null && selfieId != null) {
      return "/api/auditor/audits/" + auditId + "/selfies/" + selfieId + "/file";
    }
    return rawUrl;
  }

  public byte[] getSelfieFile(Long auditId, Long selfieId) {
    AuditSelfie selfie =
        auditSelfieRepository
            .findById(selfieId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selfie not found"));
    if (selfie.getAudit() == null || !selfie.getAudit().getId().equals(auditId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Selfie does not belong to this audit");
    }
    return storageService.download(selfie.getSelfieUrl());
  }

  public String determineContentType(Long selfieId, byte[] data) {
    if (data != null && data.length >= 4) {
      if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
        return "image/jpeg";
      }
      if ((data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
        return "image/png";
      }
      if (data.length >= 12
          && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
          && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
        return "image/webp";
      }
    }
    AuditSelfie selfie = auditSelfieRepository.findById(selfieId).orElse(null);
    if (selfie != null && selfie.getSelfieUrl() != null) {
      String lower = selfie.getSelfieUrl().toLowerCase();
      if (lower.endsWith(".png")) return "image/png";
      if (lower.endsWith(".webp")) return "image/webp";
      if (lower.endsWith(".gif")) return "image/gif";
    }
    return "image/jpeg";
  }

  private AuditSelfieDto toAuditSelfieDto(AuditSelfie selfie, String currentAuditorEmail) {
    boolean isOwner =
        selfie.getUploaderEmail() != null
            && selfie.getUploaderEmail().equalsIgnoreCase(currentAuditorEmail.trim());
    Long auditId = selfie.getAudit() != null ? selfie.getAudit().getId() : null;
    String displayUrl = Boolean.TRUE.equals(selfie.getStoragePurged())
        ? null
        : resolveSelfieDisplayUrl(auditId, selfie.getId(), selfie.getSelfieUrl());
    return new AuditSelfieDto(
        selfie.getId(),
        selfie.getType(),
        displayUrl,
        selfie.getUploaderName(),
        selfie.getUploaderEmail(),
        selfie.getUploaderType(),
        selfie.getUploaderId(),
        selfie.getCreatedAt(),
        isOwner,
        Boolean.TRUE.equals(selfie.getStoragePurged()),
        selfie.getPurgedAt());
  }

  @Transactional(readOnly = true)
  public AuditQcMediaResponse getQcMedia(String email, Long auditId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    if (!isManagerOrAdmin(email)) {
      if (email == null || email.isBlank()) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
      }
      AuditorIdentity identity = getAuditorIdentity(email);
      verifyAuditorAssigned(identity, audit);
    }

    List<AuditQcMedia> allMedia = auditQcMediaRepository.findByAuditOrderByCreatedAtAsc(audit);

    List<AuditQcMediaDto> images =
        allMedia.stream()
            .filter(m -> "IMAGE".equalsIgnoreCase(m.getMediaType()))
            .map(m -> toAuditQcMediaDto(m, email))
            .toList();

    List<AuditQcMediaDto> videos =
        allMedia.stream()
            .filter(m -> "VIDEO".equalsIgnoreCase(m.getMediaType()))
            .map(m -> toAuditQcMediaDto(m, email))
            .toList();

    AuditQcMediaDto video = videos.isEmpty() ? null : videos.get(0);

    boolean hasQcMedia = !images.isEmpty() || !videos.isEmpty();

    String storeName = audit.getEffectiveLocationName();
    String storeCode = audit.getEffectiveLocationCode();
    String cityName = audit.getEffectiveCity() != null ? audit.getEffectiveCity().getName() : null;
    String brandName = audit.getEffectiveBrandName();
    String clientName = audit.getEffectiveClientName();
    String shift =
        audit.getStore() != null && audit.getStore().getShift() != null
            ? audit.getStore().getShift().name()
            : null;

    return new AuditQcMediaResponse(
        audit.getId(),
        storeName,
        storeCode,
        cityName,
        brandName,
        clientName,
        audit.getScheduledDate(),
        shift,
        images,
        videos,
        video,
        hasQcMedia,
        images.size(),
        videos.size(),
        20,
        3);
  }

  @Transactional
  public AuditQcMediaDto uploadQcMedia(
      String email,
      Long auditId,
      String mediaType,
      Double durationSeconds,
      MultipartFile file)
      throws IOException {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
    }

    AuditorIdentity identity = getAuditorIdentity(email);
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    verifyAuditorAssigned(identity, audit);

    String contentType = file.getContentType();
    String normalizedType =
        (mediaType != null && !mediaType.isBlank())
            ? mediaType.trim().toUpperCase()
            : (contentType != null && contentType.startsWith("video/") ? "VIDEO" : "IMAGE");

    if ("VIDEO".equalsIgnoreCase(normalizedType)) {
      // Rule: At most 3 videos allowed
      long existingVideoCount =
          auditQcMediaRepository.countByAuditIdAndMediaTypeAndStoragePurgedFalse(auditId, "VIDEO");
      if (existingVideoCount >= 3) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Maximum 3 QC videos are allowed per audit. Please delete an existing video to upload a new one.");
      }

      // Rule: Max duration 1 minute (60 seconds)
      if (durationSeconds != null && durationSeconds > 60.5) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Video duration exceeds the 1-minute (60 seconds) limit (duration: "
                + Math.round(durationSeconds)
                + "s)");
      }

      // Rule: Max file size 100 MB
      long maxVideoBytes = 100L * 1024L * 1024L;
      if (file.getSize() > maxVideoBytes) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Video file exceeds the 100 MB limit (size: "
                + (file.getSize() / (1024 * 1024))
                + " MB)");
      }
    } else {
      normalizedType = "IMAGE";
      long existingImageCount =
          auditQcMediaRepository.countByAuditIdAndMediaType(auditId, "IMAGE");
      if (existingImageCount >= 20) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Maximum 20 QC images allowed per audit");
      }
    }

    String folder = "VIDEO".equals(normalizedType) ? "qc-videos" : "qc-images";
    String mediaUrl = storageService.upload(file, folder);

    String uploaderType = identity.type();
    if (SecurityUtils.isCurrentUserPm()) {
      uploaderType = "PM";
    }

    AuditQcMedia media =
        new AuditQcMedia(
            audit,
            normalizedType,
            mediaUrl,
            file.getOriginalFilename(),
            file.getSize(),
            durationSeconds,
            uploaderType,
            identity.id(),
            identity.name(),
            identity.email());

    media = auditQcMediaRepository.save(media);
    log.info(
        "Uploaded QC media [ID: {}, type: {}] for audit ID {} by '{}'",
        media.getId(),
        normalizedType,
        auditId,
        email);

    return toAuditQcMediaDto(media, email);
  }

  @Transactional
  public void deleteQcMedia(String email, Long auditId, Long mediaId) {
    Audit audit =
        auditRepository
            .findById(auditId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    AuditorIdentity identity = getAuditorIdentity(email);
    verifyAuditorAssigned(identity, audit);

    AuditQcMedia media =
        auditQcMediaRepository
            .findById(mediaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found"));

    if (media.getAudit() == null || !media.getAudit().getId().equals(auditId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Media does not belong to this audit");
    }

    if (!SecurityUtils.isCurrentUserPm()
        && !SecurityUtils.isCurrentUserBusinessHead()
        && !media.getUploaderEmail().equalsIgnoreCase(email.trim())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You can only delete your own uploaded media");
    }

    auditQcMediaRepository.delete(media);

    try {
      storageService.delete(media.getMediaUrl());
    } catch (Exception e) {
      log.warn("Could not delete QC media file from storage: {}", e.getMessage());
    }
  }

  public String resolveQcMediaDisplayUrl(Long auditId, Long mediaId, String rawUrl) {
    if (rawUrl == null || rawUrl.isBlank()) {
      return null;
    }
    String presigned = storageService.generatePresignedUrl(rawUrl, Duration.ofHours(24));
    if (presigned != null && !presigned.isBlank()) {
      return presigned;
    }
    if (auditId != null && mediaId != null) {
      return "/api/auditor/audits/" + auditId + "/qc-media/" + mediaId + "/file";
    }
    return rawUrl;
  }

  public byte[] getQcMediaFile(Long auditId, Long mediaId) {
    AuditQcMedia media =
        auditQcMediaRepository
            .findById(mediaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "QC media not found"));
    if (media.getAudit() == null || !media.getAudit().getId().equals(auditId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "QC media does not belong to this audit");
    }
    return storageService.download(media.getMediaUrl());
  }

  public String determineQcMediaContentType(Long mediaId, byte[] data) {
    AuditQcMedia media = auditQcMediaRepository.findById(mediaId).orElse(null);
    if (media != null && "VIDEO".equalsIgnoreCase(media.getMediaType())) {
      if (media.getMediaUrl() != null) {
        String lower = media.getMediaUrl().toLowerCase();
        if (lower.endsWith(".webm")) return "video/webm";
        if (lower.endsWith(".mov")) return "video/quicktime";
        if (lower.endsWith(".mkv")) return "video/x-matroska";
      }
      return "video/mp4";
    }
    return determineContentType(mediaId, data);
  }

  private AuditQcMediaDto toAuditQcMediaDto(AuditQcMedia media, String currentAuditorEmail) {
    boolean isOwner =
        media.getUploaderEmail() != null
            && media.getUploaderEmail().equalsIgnoreCase(currentAuditorEmail.trim());
    Long auditId = media.getAudit() != null ? media.getAudit().getId() : null;
    String displayUrl = Boolean.TRUE.equals(media.getStoragePurged())
        ? null
        : resolveQcMediaDisplayUrl(auditId, media.getId(), media.getMediaUrl());
    return new AuditQcMediaDto(
        media.getId(),
        media.getMediaType(),
        displayUrl,
        media.getOriginalFilename(),
        media.getFileSizeBytes(),
        media.getDurationSeconds(),
        media.getUploaderName(),
        media.getUploaderEmail(),
        media.getUploaderType(),
        media.getUploaderId(),
        media.getCreatedAt(),
        isOwner,
        Boolean.TRUE.equals(media.getStoragePurged()),
        media.getPurgedAt());
  }

  private void verifyAuditorAssigned(AuditorIdentity identity, Audit audit) {
    if (SecurityUtils.isCurrentUserPm() || SecurityUtils.isCurrentUserBusinessHead()) {
      return;
    }
    boolean isAssigned;
    if ("EMPLOYEE".equals(identity.type())) {
      isAssigned =
          assignedEmpRepository.findByAuditIn(List.of(audit)).stream()
              .anyMatch(
                  ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(identity.id()));
    } else {
      isAssigned =
          assignedAgentRepository.findByAuditIn(List.of(audit)).stream()
              .anyMatch(
                  av -> av.getVariable() != null && av.getVariable().getId().equals(identity.id()));
    }
    if (!isAssigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Auditor is not assigned to this audit");
    }
  }

  public void checkAndTriggerProformaCompletion(ProformaInvoice proforma) {
    if (proforma == null || proforma.getId() == null || notificationService == null) {
      return;
    }
    List<Audit> proformaAudits = auditRepository.findByProforma(proforma);
    if (proformaAudits == null || proformaAudits.isEmpty()) {
      return;
    }

    boolean allFinished =
        proformaAudits.stream()
            .allMatch(
                a ->
                    (a.getCompleted() != null
                            && ("APPROVED".equalsIgnoreCase(a.getCompleted().getStatus())
                                || (a.getCompleted().getStatus() == null
                                    && a.getCompleted().getApprovedAt() != null)))
                        || a.getCancelled() != null);
    long completedCount =
        proformaAudits.stream()
            .filter(
                a ->
                    a.getCompleted() != null
                        && ("APPROVED".equalsIgnoreCase(a.getCompleted().getStatus())
                            || (a.getCompleted().getStatus() == null
                                && a.getCompleted().getApprovedAt() != null)))
            .count();

    if (allFinished && completedCount > 0) {
      String link = "/audits?proformaId=" + proforma.getId();
      boolean alreadySent =
          notificationService.existsNotificationForRoleAndLink("ROLE_PROJECT_MANAGER", "SUCCESS", link)
          || notificationService.existsNotificationForRoleAndLink("ROLE_PM", "SUCCESS", link);
      if (!alreadySent) {
        String clientName =
            !proformaAudits.isEmpty() ? proformaAudits.get(0).getEffectiveClientName() : null;

        String piNum =
            proforma.getNumber() != null ? proforma.getNumber() : String.valueOf(proforma.getId());
        String title = "Proforma PI #" + piNum + " 100% Completed";
        String message =
            "All "
                + proformaAudits.size()
                + " audits for PI #"
                + piNum
                + (clientName != null ? " (" + clientName + ")" : "")
                + " have been completed. Ready for final billing.";

        notificationService.createNotification(
            null, "ROLE_PROJECT_MANAGER", title, message, "SUCCESS", link);
        log.info("Triggered 100% completion notification for Proforma PI #{}", piNum);
      }
    }
  }
}
