package com.adjectus.auditops.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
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
import com.adjectus.auditops.audit.dto.AuditDetailResponse;
import com.adjectus.auditops.audit.dto.AuditResponse;
import java.util.Collections;
import com.adjectus.auditops.audit.dto.Upcoming;
import com.adjectus.auditops.audit.dto.UpcomingFilters;
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.notification.NotificationService;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;

@Slf4j
@Service
public class AuditService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final CancelledRepository cancelledRepo;
  private final NotificationService notificationService;

  @PersistenceContext private EntityManager entityManager;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private com.adjectus.auditops.storage.StorageService storageService;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private AuditSelfieRepository auditSelfieRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private AuditQcMediaRepository auditQcMediaRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private com.adjectus.auditops.billing.BillingRequestRepository billingRequestRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private com.adjectus.auditops.billing.BillingItemRepository billingItemRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private CompletedRepository completedRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private com.adjectus.auditops.proforma.ProformaRepository proformaRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private ClientBillingService clientBillingService;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private AuditImportService auditImportService;

  public AuditService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedAgentRepository assignedAgentRepository,
      AssignedFreelancerRepository assignedFreelancerRepository,
      CancelledRepository cancelledRepository,
      NotificationService notificationService) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedAgentRepo = assignedAgentRepository;
    this.assignedFreelancerRepo = assignedFreelancerRepository;
    this.cancelledRepo = cancelledRepository;
    this.notificationService = notificationService;
  }

  public long countDistinctClients(Specification<Audit> spec) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Long> cq = cb.createQuery(Long.class);
    Root<Audit> root = cq.from(Audit.class);
    if (spec != null) {
      Predicate predicate = spec.toPredicate(root, cq, cb);
      if (predicate != null) {
        cq.where(predicate);
      }
    }
    cq.select(cb.countDistinct(root.get("store").get("brand").get("client").get("id")));
    Long res = entityManager.createQuery(cq).getSingleResult();
    return res != null ? res : 0L;
  }

  public com.adjectus.auditops.proforma.dto.AuditsValidationResponse validateAuditsFile(
      MultipartFile auditsFile,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides) {
    if (auditImportService == null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "AuditImportService not available");
    }
    return auditImportService.validateAuditsFile(
        auditsFile, clientId, clientName, regionalBizMgr, rbmNum, cityOverrides, auditorOverrides);
  }

  public com.adjectus.auditops.proforma.dto.AuditsValidationResponse validateAuditsFile(
      MultipartFile auditsFile,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum) {
    return validateAuditsFile(
        auditsFile, clientId, clientName, regionalBizMgr, rbmNum, Collections.emptyMap(), Collections.emptyMap());
  }

  public Map<String, Object> importAudits(
      MultipartFile auditsFile,
      Map<String, MultipartFile> piDocFiles,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides,
      MultipartFile commonDoc)
      throws IOException {
    if (auditImportService == null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "AuditImportService not available");
    }
    return auditImportService.importAudits(
        auditsFile, piDocFiles, cityOverrides, auditorOverrides, commonDoc);
  }

  public byte[] generateAuditsTemplate() throws IOException {
    if (auditImportService == null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "AuditImportService not available");
    }
    return auditImportService.generateAuditsTemplate();
  }

  public byte[] generateOyoAuditsTemplate() throws IOException {
    if (auditImportService == null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "AuditImportService not available");
    }
    return auditImportService.generateOyoAuditsTemplate();
  }

  public byte[] getAuditsTemplate(boolean isOyo) throws IOException {
    return isOyo ? generateOyoAuditsTemplate() : generateAuditsTemplate();
  }

  public List<Upcoming> getUpcomingAudits(Sort sort, DateRange dateRange) {
    return getUpcomingAudits(
        sort, new UpcomingFilters(null, null, null, null, null, null, dateRange, dateRange));
  }

  public List<Upcoming> getUpcomingAudits(Sort sort, UpcomingFilters filters) {
    Sort sorting = mapSortOrders(sort);

    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isNotCancelled())
            .and(AuditSpecifications.scopeToCurrentUser());

    DateRange effectiveRange = filters != null ? filters.effectiveDateRange() : null;
    if (effectiveRange != null && (effectiveRange.from() != null || effectiveRange.to() != null)) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(effectiveRange));
    } else {
      Specification<Audit> hasScheduledDate =
          (root, query, cb) -> cb.isNotNull(root.get("auditDate"));
      Specification<Audit> isFutureOrToday =
          (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("auditDate"), LocalDate.now());
      Specification<Audit> notCompleted =
          AuditSpecifications.isNotCompletedOrSubmitted();

      if (filters != null && "completed".equalsIgnoreCase(filters.status())) {
        spec = spec.and(hasScheduledDate);
      } else {
        spec = spec.and(hasScheduledDate).and(isFutureOrToday).and(notCompleted);
      }
    }

    if (filters != null) {
      if (filters.clientId() != null) {
        spec = spec.and(AuditSpecifications.hasClientId(filters.clientId()));
      }
      if (filters.cityId() != null) {
        spec = spec.and(AuditSpecifications.hasCityId(filters.cityId()));
      }
      if (filters.q() != null && !filters.q().isBlank()) {
        String q = filters.q().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }
      if (filters.vendorId() != null) {
        spec = spec.and(AuditSpecifications.hasVendorId(filters.vendorId()));
      }
      if (filters.employeeId() != null) {
        spec = spec.and(AuditSpecifications.hasEmployeeId(filters.employeeId()));
      }
      if (filters.status() != null
          && !filters.status().isBlank()
          && !"all".equalsIgnoreCase(filters.status().trim())) {
        String st = filters.status().trim().toLowerCase();
        switch (st) {
          case "unassigned" -> spec = spec.and(AuditSpecifications.isUnassigned());
          case "scheduled" -> spec = spec.and(AuditSpecifications.isScheduled());
          case "assigned", "allocated" -> spec = spec.and(AuditSpecifications.isAllocated());
          case "completed" -> spec = spec.and(AuditSpecifications.isCompleted());
          default -> {}
        }
      }
      if (SecurityUtils.isCurrentUserBusinessHead() && filters.pmId() != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
      }
    }

    Pageable pageable = PageRequest.of(0, 1000, sorting);
    List<Audit> audits = repo.findAll(spec, pageable).getContent();
    return mapAuditsToUpcoming(audits, sort);
  }

  public List<Upcoming> getPendingAudits(Sort sort, UpcomingFilters filters) {
    Sort sorting = Sort.by(Sort.Order.asc("auditDate").nullsLast(), Sort.Order.desc("id"));
    if (sort != null && sort.isSorted()) {
      sorting = mapSortOrders(sort);
    }

    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isPendingCompletion())
            .and(AuditSpecifications.scopeToCurrentUser());

    DateRange effectiveRange = filters != null ? filters.effectiveDateRange() : null;
    if (effectiveRange != null && (effectiveRange.from() != null || effectiveRange.to() != null)) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(effectiveRange));
    }

    if (filters != null) {
      if (filters.clientId() != null) {
        spec = spec.and(AuditSpecifications.hasClientId(filters.clientId()));
      }
      if (filters.cityId() != null) {
        spec = spec.and(AuditSpecifications.hasCityId(filters.cityId()));
      }
      if (filters.q() != null && !filters.q().isBlank()) {
        String q = filters.q().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }
      if (filters.vendorId() != null) {
        spec = spec.and(AuditSpecifications.hasVendorId(filters.vendorId()));
      }
      if (filters.employeeId() != null) {
        spec = spec.and(AuditSpecifications.hasEmployeeId(filters.employeeId()));
      }
      if (filters.status() != null
          && !filters.status().isBlank()
          && !"all".equalsIgnoreCase(filters.status().trim())) {
        String st = filters.status().trim().toLowerCase();
        switch (st) {
          case "unassigned" -> spec = spec.and(AuditSpecifications.isUnassigned());
          case "scheduled" -> spec = spec.and(AuditSpecifications.isScheduled());
          case "assigned", "allocated" -> spec = spec.and(AuditSpecifications.isAllocated());
          case "unscheduled" -> spec = spec.and(AuditSpecifications.isUnscheduled());
          default -> {}
        }
      }
      if (SecurityUtils.isCurrentUserBusinessHead() && filters.pmId() != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
      }
    }

    Pageable pageable = PageRequest.of(0, 1000, sorting);
    List<Audit> audits = repo.findAll(spec, pageable).getContent();
    return mapAuditsToUpcoming(audits, sort);
  }

  private Sort mapSortOrders(Sort sort) {
    if (sort == null || !sort.isSorted()) {
      return Sort.by("auditDate").ascending();
    }
    List<Sort.Order> mappedOrders = new ArrayList<>();
    for (Sort.Order order : sort) {
      String prop = order.getProperty();
      String mappedProp =
          switch (prop) {
            case "store" -> "store.name";
            case "city" -> "store.city.name";
            case "client" -> "store.brand.client.name";
            case "vendor" -> "vendor.name";
            case "scheduledDate", "auditDate" -> "auditDate";
            case "id" -> "id";
            default -> null;
          };
      if (mappedProp != null) {
        mappedOrders.add(new Sort.Order(order.getDirection(), mappedProp));
      }
    }
    return !mappedOrders.isEmpty() ? Sort.by(mappedOrders) : Sort.by("auditDate").ascending();
  }

  private List<Upcoming> mapAuditsToUpcoming(List<Audit> audits, Sort sort) {
    if (audits.isEmpty()) {
      return List.of();
    }

    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(audits);
    List<AssignedFreelancer> assignedFreelancers = assignedFreelancerRepo.findByAuditIn(audits);
    List<AssignedAgent> assignedAgents = assignedAgentRepo.findByAuditIn(audits);

    List<Upcoming> result =
        audits.stream()
            .map(
                (aud) -> {
                  List<String> auditors = new ArrayList<>();
                  List<Long> employeeIds = new ArrayList<>();
                  assignedEmps.stream()
                      .filter((ae) -> ae.getAudit().getId().equals(aud.getId()) && ae.getEmployee() != null)
                      .forEach(ae -> {
                        auditors.add(ae.getEmployee().getName());
                        employeeIds.add(ae.getEmployee().getId());
                      });

                  List<com.adjectus.auditops.vendor.Variable> vars =
                      assignedAgents.stream()
                          .filter((aa) -> aa.getAudit().getId().equals(aud.getId()) && aa.getVariable() != null)
                          .map(AssignedAgent::getVariable)
                          .toList();
                  String agentName = vars.isEmpty() ? null : vars.stream().map(com.adjectus.auditops.vendor.Variable::getName).collect(java.util.stream.Collectors.joining(", "));
                  Long agentId = vars.isEmpty() ? null : vars.get(0).getId();
                  List<Long> agentIds = vars.stream().map(com.adjectus.auditops.vendor.Variable::getId).toList();

                  List<com.adjectus.auditops.freelancer.Freelancer> fls =
                      assignedFreelancers.stream()
                          .filter((af) -> af.getAudit().getId().equals(aud.getId()) && af.getFreelancer() != null)
                          .map(AssignedFreelancer::getFreelancer)
                          .toList();
                  String freelancerName = fls.isEmpty() ? null : fls.stream().map(com.adjectus.auditops.freelancer.Freelancer::getName).collect(java.util.stream.Collectors.joining(", "));
                  List<String> freelancerNames = fls.stream().map(com.adjectus.auditops.freelancer.Freelancer::getName).toList();
                  List<Long> freelancerIds = fls.stream().map(com.adjectus.auditops.freelancer.Freelancer::getId).toList();

                  List<com.adjectus.auditops.vendor.Vendor> vends =
                      vars.stream()
                          .map(com.adjectus.auditops.vendor.Variable::getVendor)
                          .filter(java.util.Objects::nonNull)
                          .distinct()
                          .toList();
                  List<Long> vendorIds = new ArrayList<>(vends.stream().map(com.adjectus.auditops.vendor.Vendor::getId).toList());
                  List<String> vendorNames = new ArrayList<>(vends.stream().map(com.adjectus.auditops.vendor.Vendor::getName).toList());
                  Long vendorId = vendorIds.isEmpty() ? null : vendorIds.get(0);
                  String vendorName = vendorNames.isEmpty() ? null : String.join(", ", vendorNames);

                  String status;
                  if (aud.getCancelled() != null) {
                    status = "cancelled";
                  } else if (aud.getCompleted() != null) {
                    if ("APPROVED".equalsIgnoreCase(aud.getCompleted().getStatus())
                        && aud.getCompleted().getApprovedAt() != null) {
                      status = "completed";
                    } else if ("IN_REVIEW".equalsIgnoreCase(aud.getCompleted().getStatus())
                        || "REJECTED".equalsIgnoreCase(aud.getCompleted().getStatus())) {
                      status = "in_review";
                    } else if (!vendorIds.isEmpty() || !auditors.isEmpty() || !vars.isEmpty() || !fls.isEmpty()) {
                      status = "assigned";
                    } else if (aud.getScheduledDate() == null) {
                      status = "unscheduled";
                    } else {
                      status = "unassigned";
                    }
                  } else if (!vendorIds.isEmpty() || !auditors.isEmpty() || !vars.isEmpty() || !fls.isEmpty()) {
                    status = "assigned";
                  } else if (aud.getScheduledDate() == null) {
                    status = "unscheduled";
                  } else {
                    status = "unassigned";
                  }

                  return new Upcoming(
                      aud.getId(),
                      aud.getScheduledDate(),
                      aud.getStore() != null ? aud.getStore().getCode() : null,
                      aud.getStore() != null ? aud.getStore().getName() : null,
                      aud.getStore() != null && aud.getStore().getCity() != null ? aud.getStore().getCity().getName() : null,
                      aud.getStore() != null && aud.getStore().getBrand() != null && aud.getStore().getBrand().getClient() != null ? aud.getStore().getBrand().getClient().getName() : null,
                      auditors,
                      employeeIds,
                      vendorName,
                      status,
                      vendorId,
                      vendorIds,
                      vendorNames,
                      agentName,
                      agentId,
                      agentIds,
                      freelancerName,
                      freelancerNames,
                      freelancerIds);
                })
            .toList();

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        if ("employees".equals(order.getProperty())
            || "internalEmployees".equals(order.getProperty())) {
          Comparator<Upcoming> comp =
              Comparator.comparing(
                  u ->
                      u.internalEmployees().isEmpty()
                          ? ""
                          : String.join(", ", u.internalEmployees()),
                  String.CASE_INSENSITIVE_ORDER);
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          result = result.stream().sorted(comp).toList();
          break;
        } else if ("status".equals(order.getProperty())) {
          Comparator<Upcoming> comp =
              Comparator.comparing(
                  u -> u.status() != null ? u.status() : "",
                  String.CASE_INSENSITIVE_ORDER);
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          result = result.stream().sorted(comp).toList();
          break;
        }
      }
    }

    return result;
  }

  public List<Upcoming> getAuditsForNext7Days(Sort sort) {
    return getUpcomingAudits(sort, (UpcomingFilters) null);
  }

  public List<Upcoming> getUpcoming() {
    return getUpcomingAudits(null, (UpcomingFilters) null);
  }

  public Long getTodayCount() {
    return getTodayCount(null);
  }

  public Long getTodayCount(Long pmId) {
    return getTodayCount(pmId, null);
  }

  public Long getTodayCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isScheduledToday();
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

  public Long getTomorrowCount() {
    return getTomorrowCount(null, null);
  }

  public Long getTomorrowCount(Long pmId) {
    return getTomorrowCount(pmId, null);
  }

  public Long getTomorrowCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isScheduledTomorrow();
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

  public Long getPendingCompletionCount() {
    return getPendingCompletionCount(null, null, null);
  }

  public Long getPendingCompletionCount(Long pmId) {
    return getPendingCompletionCount(pmId, null, null);
  }

  public Long getPendingCompletionCount(Long pmId, DateRange dateRange) {
    return getPendingCompletionCount(pmId, dateRange, null);
  }

  public Long getPendingCompletionCount(Long pmId, DateRange dateRange, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isPendingCompletion();
    if (dateRange != null && (dateRange.from() != null || dateRange.to() != null)) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (SecurityUtils.isCurrentUserBusinessHead()) {
      if (pmId != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
      }
      if (Boolean.TRUE.equals(isOyo)) {
        spec = spec.and(AuditSpecifications.isOyoPool());
      } else if (Boolean.FALSE.equals(isOyo)) {
        spec = spec.and(org.springframework.data.jpa.domain.Specification.not(AuditSpecifications.isOyoPool()));
      }
    } else {
      spec = spec.and(AuditSpecifications.scopeToCurrentUser());
    }
    return repo.count(spec);
  }

  public String getCurrentPmEmailOrNull() {
    return SecurityUtils.isCurrentUserPm() ? SecurityUtils.getCurrentUserEmail().orElse(null) : null;
  }

  public List<CityCount> getAuditsByCity(Sort sort, DateRange dateRange) {
    return getAuditsByCity(sort, dateRange, null);
  }

  public List<CityCount> getAuditsByCity(Sort sort, DateRange dateRange, String targetPmEmail) {
    String pmEmail =
        SecurityUtils.isCurrentUserPm()
            ? SecurityUtils.getCurrentUserEmail().orElse(null)
            : targetPmEmail;
    List<CityCount> cities =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? repo.getAuditsByCity(dateRange.from(), dateRange.to(), pmEmail)
                : repo.getAuditsByCity(pmEmail));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<CityCount> comp =
            switch (prop) {
              case "city" ->
                  Comparator.comparing(
                      c -> c.getCity() != null ? c.getCity() : "", String.CASE_INSENSITIVE_ORDER);
              case "pending" ->
                  Comparator.comparing(c -> c.getPending() != null ? c.getPending() : 0L);
              case "scheduled" ->
                  Comparator.comparing(c -> c.getScheduled() != null ? c.getScheduled() : 0L);
              case "assigned" ->
                  Comparator.comparing(c -> c.getAssigned() != null ? c.getAssigned() : 0L);
              case "completed" ->
                  Comparator.comparing(c -> c.getCompleted() != null ? c.getCompleted() : 0L);
              case "total" -> Comparator.comparing(c -> c.getTotal() != null ? c.getTotal() : 0L);
              case "id" -> Comparator.comparing(c -> c.getId() != null ? c.getId() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          cities.sort(comp);
          break;
        }
      }
    }
    return cities;
  }

  public List<CityCount> getAuditsByCity(Sort sort) {
    return getAuditsByCity(sort, null);
  }

  public List<CityCount> getAuditsByCity() {
    return getAuditsByCity(null, null);
  }

  public List<ClientCount> getAuditsByClient(Sort sort, DateRange dateRange) {
    return getAuditsByClient(sort, dateRange, null);
  }

  public List<ClientCount> getAuditsByClient(Sort sort, DateRange dateRange, String targetPmEmail) {
    String pmEmail =
        SecurityUtils.isCurrentUserPm()
            ? SecurityUtils.getCurrentUserEmail().orElse(null)
            : targetPmEmail;
    List<ClientCount> clients =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? repo.getAuditsByClient(dateRange.from(), dateRange.to(), pmEmail)
                : repo.getAuditsByClient(pmEmail));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<ClientCount> comp =
            switch (prop) {
              case "client" ->
                  Comparator.comparing(
                      c -> c.getClient() != null ? c.getClient() : "",
                      String.CASE_INSENSITIVE_ORDER);
              case "pending" ->
                  Comparator.comparing(c -> c.getPending() != null ? c.getPending() : 0L);
              case "scheduled" ->
                  Comparator.comparing(c -> c.getScheduled() != null ? c.getScheduled() : 0L);
              case "assigned" ->
                  Comparator.comparing(c -> c.getAssigned() != null ? c.getAssigned() : 0L);
              case "completed" ->
                  Comparator.comparing(c -> c.getCompleted() != null ? c.getCompleted() : 0L);
              case "total" -> Comparator.comparing(c -> c.getTotal() != null ? c.getTotal() : 0L);
              case "id" -> Comparator.comparing(c -> c.getId() != null ? c.getId() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          clients.sort(comp);
          break;
        }
      }
    }
    return clients;
  }

  public List<ClientCount> getAuditsByClient(Sort sort) {
    return getAuditsByClient(sort, null);
  }

  public List<ClientCount> getAuditsByClient() {
    return getAuditsByClient(null, null);
  }

  public Optional<AuditDetailResponse> getAuditDetails(Long id) {
    Optional<Audit> opt = repo.findById(id);
    if (opt.isEmpty()) {
      return Optional.empty();
    }
    Audit audit = opt.get();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedAgent> assignedAgents = assignedAgentRepo.findByAuditIn(List.of(audit));
    List<AssignedFreelancer> assignedFreelancers =
        assignedFreelancerRepo.findByAuditIn(List.of(audit));
    List<com.adjectus.auditops.vendor.Vendor> vendors =
        assignedAgents.stream()
            .map(AssignedAgent::getVariable)
            .filter(Objects::nonNull)
            .map(v -> v.getVendor())
            .filter(Objects::nonNull)
            .distinct()
            .toList();

    String status = "pending";
    if (audit.getCancelled() != null) {
      status = "cancelled";
    } else if (audit.getCompleted() != null
        && "APPROVED".equalsIgnoreCase(audit.getCompleted().getStatus())
        && audit.getCompleted().getApprovedAt() != null) {
      status = "completed";
    } else if (audit.getCompleted() != null
        && ("REJECTED".equalsIgnoreCase(audit.getCompleted().getStatus())
            || "IN_REVIEW".equalsIgnoreCase(audit.getCompleted().getStatus()))) {
      status = "in_review";
    } else if (!assignedEmps.isEmpty()
        || !assignedAgents.isEmpty()
        || !assignedFreelancers.isEmpty()) {
      status = "assigned";
    } else if (audit.getScheduledDate() == null) {
      status = "unscheduled";
    } else {
      LocalDate today = LocalDate.now();
      LocalTime now = LocalTime.now();
      boolean isNightShift =
          (audit.getTimeFrom() != null && audit.getTimeTo() != null)
              ? audit.getTimeTo().isBefore(audit.getTimeFrom())
              : (audit.getStore() != null && audit.getStore().getShift() == Shift.NIGHT_SHIFT);

      if (audit.getScheduledDate().isBefore(today)) {
        if (isNightShift && audit.getScheduledDate().isEqual(today.minusDays(1))) {
          if (audit.getTimeTo() != null && !now.isBefore(audit.getTimeTo())) {
            status = "missed";
          } else {
            status = "unassigned";
          }
        } else {
          status = "missed";
        }
      } else if (audit.getScheduledDate().isEqual(today)) {
        if (audit.getTimeTo() != null) {
          if (!isNightShift && !now.isBefore(audit.getTimeTo())) {
            status = "missed";
          } else {
            status = "unassigned";
          }
        } else {
          status = "unassigned";
        }
      } else {
        status = "unassigned";
      }
    }

    Completed completedDto = null;
    if (audit.getCompleted() != null) {
      Completed orig = audit.getCompleted();
      String varUrl = orig.getVarianceReportUrl();
      String signUrl = orig.getSignOffCopyUrl();
      if (storageService != null) {
        if (varUrl != null && !varUrl.isBlank()) {
          String presignedVar =
              storageService.generatePresignedUrl(varUrl, java.time.Duration.ofHours(24));
          if (presignedVar != null) {
            varUrl = presignedVar;
          }
        }
        if (signUrl != null && !signUrl.isBlank()) {
          String presignedSign =
              storageService.generatePresignedUrl(signUrl, java.time.Duration.ofHours(24));
          if (presignedSign != null) {
            signUrl = presignedSign;
          }
        }
      }
      completedDto = new Completed(orig, signUrl, varUrl);
    }

    if (audit.getExternalAccessToken() == null || audit.getExternalAccessToken().isBlank()) {
      audit.setExternalAccessToken(generateAccessToken());
      if (audit.getId() != null) {
        repo.save(audit);
      }
    }
    String token = audit.getExternalAccessToken();

    boolean canReject = canRejectFieldActivity(audit);

    Double billingAmount = null;
    String billingExplanation = null;
    if (clientBillingService != null) {
      var calc = clientBillingService.calculateBilling(audit);
      billingAmount = calc.amount();
      billingExplanation = calc.explanation();
    }

    return Optional.of(
        new AuditDetailResponse(
            audit.getId(),
            status,
            audit.getStockQty(),
            audit.getStockValue(),
            audit.getScheduledDate(),
            audit.getTimeFrom(),
            audit.getTimeTo(),
            audit.getAssignedAt(),
            audit.getStore(),
            audit.getProforma(),
            vendors.isEmpty() ? null : vendors.get(0),
            completedDto,
            audit.getCancelled(),
            assignedEmps,
            assignedAgents,
            assignedFreelancers,
            vendors,
            token,
            canReject,
            audit.getNote(),
            assignedEmps.size() + assignedAgents.size() + assignedFreelancers.size(),
            audit.getPhysicalStockQty(),
            audit.getPhysicalStockValue(),
            billingAmount,
            billingExplanation));
  }

  public List<AuditResponse> toAuditResponses(List<Audit> audits) {
    if (audits == null || audits.isEmpty()) {
      return Collections.emptyList();
    }
    List<AssignedEmployee> assignedEmployees = assignedEmpRepo.findByAuditIn(audits);
    List<AssignedAgent> assignedAgents = assignedAgentRepo.findByAuditIn(audits);
    List<AssignedFreelancer> assignedFreelancers = assignedFreelancerRepo.findByAuditIn(audits);

    Map<Long, List<AssignedEmployee>> empsByAudit =
        assignedEmployees.stream()
            .filter(ae -> ae.getAudit() != null)
            .collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));
    Map<Long, List<AssignedAgent>> agentsByAudit =
        assignedAgents.stream()
            .filter(aa -> aa.getAudit() != null)
            .collect(Collectors.groupingBy(aa -> aa.getAudit().getId()));
    Map<Long, List<AssignedFreelancer>> freeByAudit =
        assignedFreelancers.stream()
            .filter(af -> af.getAudit() != null)
            .collect(Collectors.groupingBy(af -> af.getAudit().getId()));

    return audits.stream()
        .map(
            audit ->
                AuditResponse.from(
                    audit,
                    empsByAudit.get(audit.getId()),
                    agentsByAudit.get(audit.getId()),
                    freeByAudit.get(audit.getId())))
        .toList();
  }

  public AuditResponse toAuditResponse(Audit audit) {
    if (audit == null) return null;
    return toAuditResponses(List.of(audit)).stream().findFirst().orElse(null);
  }

  @Transactional(readOnly = true)
  public Optional<Audit> findById(Long id) {
    return repo.findById(id);
  }

  @Transactional(readOnly = true)
  public Page<AuditResponse> getAllAudits(Specification<Audit> spec, Pageable pageable) {
    Page<Audit> page = repo.findAll(spec, pageable);
    List<AuditResponse> responses = toAuditResponses(page.getContent());
    return new PageImpl<>(responses, pageable, page.getTotalElements());
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit cancelAudit(Long auditId, String reason) {
    Audit audit =
        repo.findById(auditId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Audit with ID " + auditId + " not found"));

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audit is already cancelled");
    }
    if (audit.getCompleted() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot cancel a completed audit");
    }

    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
    List<AssignedFreelancer> freelancers =
        assignedFreelancerRepo.findByAuditIn(List.of(audit));

    Cancelled cancelled =
        new Cancelled(
            null,
            LocalDate.now(),
            reason != null && !reason.isBlank() ? reason.trim() : "Cancelled by project manager");
    cancelled = cancelledRepo.save(cancelled);

    audit.setCancelled(cancelled);
    Audit saved = repo.save(audit);

    notifyCancelledAuditors(saved, emps, vars, freelancers, reason);

    return saved;
  }

  private void notifyCancelledAuditors(
      Audit audit,
      List<AssignedEmployee> emps,
      List<AssignedAgent> vars,
      List<AssignedFreelancer> freelancers,
      String reason) {
    if (notificationService == null || audit == null) {
      return;
    }

    Set<String> recipientEmails = new HashSet<>();
    if (emps != null) {
      for (AssignedEmployee ae : emps) {
        if (ae.getEmployee() != null
            && ae.getEmployee().getEmail() != null
            && !ae.getEmployee().getEmail().isBlank()) {
          recipientEmails.add(ae.getEmployee().getEmail().toLowerCase().trim());
        }
      }
    }
    if (vars != null) {
      for (AssignedAgent av : vars) {
        if (av.getVariable() != null
            && av.getVariable().getEmail() != null
            && !av.getVariable().getEmail().isBlank()) {
          recipientEmails.add(av.getVariable().getEmail().toLowerCase().trim());
        }
      }
    }
    if (freelancers != null) {
      for (AssignedFreelancer af : freelancers) {
        if (af.getFreelancer() != null
            && af.getFreelancer().getEmail() != null
            && !af.getFreelancer().getEmail().isBlank()) {
          recipientEmails.add(af.getFreelancer().getEmail().toLowerCase().trim());
        }
      }
    }

    if (recipientEmails.isEmpty()) {
      return;
    }

    String storeInfo = "Audit #" + audit.getId();
    if (audit.getStore() != null) {
      String storeName = audit.getStore().getName();
      String clientName =
          audit.getStore().getBrand() != null
                  && audit.getStore().getBrand().getClient() != null
              ? audit.getStore().getBrand().getClient().getName()
              : null;
      if (storeName != null && clientName != null) {
        storeInfo += " at " + storeName + " (" + clientName + ")";
      } else if (storeName != null) {
        storeInfo += " at " + storeName;
      }
    }

    String title = "Audit #" + audit.getId() + " Cancelled";
    String message =
        storeInfo
            + " has been cancelled"
            + (reason != null && !reason.isBlank() ? ": " + reason.trim() : ".");

    for (String email : recipientEmails) {
      notificationService.createNotification(
          email, "ROLE_AUDITOR", title, message, "WARNING", "/auditor/upcoming");
      log.info(
          "Sent cancellation notification to auditor '{}' for audit ID {}", email, audit.getId());
    }
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> cancelAuditsBulk(List<Long> auditIds, String reason) {
    if (auditIds == null || auditIds.isEmpty()) {
      return List.of();
    }
    List<Audit> cancelledList = new ArrayList<>();
    for (Long id : auditIds) {
      cancelledList.add(cancelAudit(id, reason));
    }
    return cancelledList;
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit resetToPending(Long auditId) {
    Audit audit =
        repo.findById(auditId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Audit with ID " + auditId + " not found"));

    if (audit.getCancelled() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Audit is not cancelled");
    }

    Cancelled oldCancelled = audit.getCancelled();
    audit.setCancelled(null);
    audit.setScheduledDate(null);
    audit.setAssignedAt(null);

    assignedEmpRepo.deleteByAudit(audit);
    assignedAgentRepo.deleteByAudit(audit);
    assignedFreelancerRepo.deleteByAudit(audit);

    Audit saved = repo.save(audit);

    if (oldCancelled != null && oldCancelled.getId() != null) {
      cancelledRepo.delete(oldCancelled);
    }

    return saved;
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> resetToPendingBulk(List<Long> auditIds) {
    if (auditIds == null || auditIds.isEmpty()) {
      return List.of();
    }
    List<Audit> result = new ArrayList<>();
    for (Long id : auditIds) {
      result.add(resetToPending(id));
    }
    return result;
  }

  @Transactional(rollbackFor = Exception.class)
  public void deleteAudit(Long id) {
    if (id == null) {
      return;
    }
    Audit audit = repo.findById(id).orElse(null);
    if (audit == null) {
      return;
    }

    if ("completed".equalsIgnoreCase(audit.getStatus()) || audit.getCompleted() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot delete audit with completed status (Audit ID: " + audit.getId() + ").");
    }

    ProformaInvoice pi = audit.getProforma();

    if (assignedEmpRepo != null) assignedEmpRepo.deleteByAudit(audit);
    if (assignedAgentRepo != null) assignedAgentRepo.deleteByAudit(audit);
    if (assignedFreelancerRepo != null) assignedFreelancerRepo.deleteByAudit(audit);
    if (auditSelfieRepo != null) auditSelfieRepo.deleteByAudit(audit);
    if (auditQcMediaRepo != null) auditQcMediaRepo.deleteByAudit(audit);

    if (billingRequestRepo != null) {
      billingRequestRepo.findByAuditIdWithItems(id).ifPresent(br -> {
        if (billingItemRepo != null && br.getItems() != null && !br.getItems().isEmpty()) {
          billingItemRepo.deleteAll(br.getItems());
        }
        billingRequestRepo.delete(br);
      });
    }

    Cancelled oldCancelled = audit.getCancelled();
    Completed oldCompleted = audit.getCompleted();
    audit.setCancelled(null);
    audit.setCompleted(null);
    repo.saveAndFlush(audit);

    if (oldCancelled != null && cancelledRepo != null) {
      cancelledRepo.delete(oldCancelled);
    }
    if (oldCompleted != null && completedRepo != null) {
      completedRepo.delete(oldCompleted);
    }

    repo.delete(audit);
    repo.flush();

    if (pi != null && proformaRepo != null) {
      long remainingAudits = repo.countByProforma(pi);
      if (remainingAudits == 0) {
        proformaRepo.delete(pi);
        proformaRepo.flush();
      }
    }
  }

  @Transactional(rollbackFor = Exception.class)
  public void deleteAudits(List<Long> ids) {
    if (ids == null || ids.isEmpty()) {
      return;
    }
    for (Long id : ids) {
      deleteAudit(id);
    }
  }

  @Transactional(rollbackFor = Exception.class)
  public AuditDetailResponse resetActivity(Long auditId) {
    Audit audit = repo.findById(auditId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found"));

    if (!SecurityUtils.isCurrentUserPm() && !SecurityUtils.isCurrentUserBusinessHead()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only PM or Business Head can reset activity content");
    }

    // 1. Delete all selfies
    if (auditSelfieRepo != null) {
      List<AuditSelfie> selfies = auditSelfieRepo.findByAuditIdOrderByCreatedAtAsc(auditId);
      for (AuditSelfie selfie : selfies) {
        if (storageService != null && selfie.getSelfieUrl() != null) {
          try {
            storageService.delete(selfie.getSelfieUrl());
          } catch (Exception e) {
            log.warn("Failed to delete selfie file: {}", selfie.getSelfieUrl(), e);
          }
        }
      }
      auditSelfieRepo.deleteAll(selfies);
    }

    // 2. Clear assigned employee and variable selfie fields
    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
    for (AssignedEmployee ae : emps) {
      ae.setReachedSelfieUrl(null);
      ae.setReachedAt(null);
      ae.setLeavingSelfieUrl(null);
      ae.setLeavingAt(null);
    }
    assignedEmpRepo.saveAll(emps);

    List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
    for (AssignedAgent av : vars) {
      av.setReachedSelfieUrl(null);
      av.setReachedAt(null);
      av.setLeavingSelfieUrl(null);
      av.setLeavingAt(null);
    }
    assignedAgentRepo.saveAll(vars);

    // 3. Delete all QC media
    if (auditQcMediaRepo != null) {
      List<AuditQcMedia> mediaList = auditQcMediaRepo.findByAuditIdOrderByCreatedAtAsc(auditId);
      for (AuditQcMedia media : mediaList) {
        if (storageService != null && media.getMediaUrl() != null) {
          try {
            storageService.delete(media.getMediaUrl());
          } catch (Exception e) {
            log.warn("Failed to delete QC media file: {}", media.getMediaUrl(), e);
          }
        }
      }
      auditQcMediaRepo.deleteAll(mediaList);
    }

    // 4. Delete Completed record & files if present
    if (audit.getCompleted() != null) {
      Completed completed = audit.getCompleted();
      if (storageService != null) {
        if (completed.getSignOffCopyUrl() != null) {
          try {
            storageService.delete(completed.getSignOffCopyUrl());
          } catch (Exception e) {
            log.warn("Failed to delete sign-off copy: {}", completed.getSignOffCopyUrl(), e);
          }
        }
        if (completed.getVarianceReportUrl() != null) {
          try {
            storageService.delete(completed.getVarianceReportUrl());
          } catch (Exception e) {
            log.warn("Failed to delete variance report: {}", completed.getVarianceReportUrl(), e);
          }
        }
      }
      audit.setCompleted(null);
      if (completedRepo != null) {
        completedRepo.delete(completed);
      }
    }

    // 5. Invalidate old external access token & generate new one
    audit.setExternalAccessToken(generateAccessToken());
    audit.setPhysicalStockQty(null);
    audit.setPhysicalStockValue(null);
    repo.save(audit);

    return getAuditDetails(auditId).orElseThrow();
  }

  @Transactional
  public AuditDetailResponse updatePhysicalStock(Long auditId, Integer qty, Double val) {
    Audit audit = repo.findById(auditId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + auditId));

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot update physical stock for cancelled audit");
    }

    audit.setPhysicalStockQty(qty);
    audit.setPhysicalStockValue(val);

    if (audit.getCompleted() != null) {
      Completed completed = audit.getCompleted();
      completed.setPhysicalStockQty(qty);
      completed.setPhysicalStockValue(val);
      if (completedRepo != null) {
        completedRepo.save(completed);
      }
    }

    repo.save(audit);
    return getAuditDetails(auditId).orElseThrow();
  }

  public boolean canRejectFieldActivity(Audit audit) {
    if (audit == null) return false;

    String pmEmail = (audit.getProforma() != null && audit.getProforma().getProjectManager() != null)
        ? audit.getProforma().getProjectManager().getEmail()
        : null;

    if (auditSelfieRepo != null) {
      List<AuditSelfie> selfies = auditSelfieRepo.findByAuditOrderByCreatedAtAsc(audit);
      boolean hasAuditorSelfie = selfies.stream().anyMatch(s -> {
        if ("PM".equalsIgnoreCase(s.getUploaderType())) return false;
        if (pmEmail != null && pmEmail.equalsIgnoreCase(s.getUploaderEmail())) return false;
        return true;
      });
      if (hasAuditorSelfie) return true;
    }

    if (auditQcMediaRepo != null) {
      List<AuditQcMedia> qcMedia = auditQcMediaRepo.findByAuditOrderByCreatedAtAsc(audit);
      boolean hasAuditorQc = qcMedia.stream().anyMatch(q -> {
        if ("PM".equalsIgnoreCase(q.getUploaderType())) return false;
        if (pmEmail != null && pmEmail.equalsIgnoreCase(q.getUploaderEmail())) return false;
        return true;
      });
      if (hasAuditorQc) return true;
    }

    Completed c = audit.getCompleted();
    if (c != null) {
      if (Boolean.TRUE.equals(c.getVarianceReportUploadedByAuditor())) return true;
      if (Boolean.TRUE.equals(c.getSignOffCopyUploadedByAuditor())) return true;
      if (c.getSubmittedAt() != null && c.getApprovedAt() == null
          && c.getVarianceReportUploadedByAuditor() == null
          && c.getSignOffCopyUploadedByAuditor() == null) {
        return true;
      }
    }

    return false;
  }

  @Transactional
  public AuditDetailResponse uploadVarianceReport(Long auditId, MultipartFile file, String email) throws IOException {
    Audit audit = repo.findById(auditId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + auditId));

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot upload documents to a cancelled audit");
    }

    boolean isPmOrAdmin = SecurityUtils.isCurrentUserPm()
        || SecurityUtils.isCurrentUserBusinessHead();

    boolean isAuditor = !isPmOrAdmin;

    if (isAuditor) {
      List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
      List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
      List<AssignedFreelancer> freelancers = assignedFreelancerRepo.findByAuditIn(List.of(audit));
      boolean isAssigned = (email != null) && (
          emps.stream().anyMatch(ae -> ae.getEmployee() != null && email.equalsIgnoreCase(ae.getEmployee().getEmail()))
          || vars.stream().anyMatch(aa -> aa.getVariable() != null && email.equalsIgnoreCase(aa.getVariable().getEmail()))
          || freelancers.stream().anyMatch(af -> af.getFreelancer() != null && email.equalsIgnoreCase(af.getFreelancer().getEmail()))
      );
      if (!isAssigned) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to upload documents for this audit");
      }
    }

    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file provided");
    }

    String varianceUrl = storageService != null ? storageService.upload(file, "variance-reports") : "variance-reports/" + file.getOriginalFilename();

    Completed completed = audit.getCompleted();
    if (completed == null) {
      completed = new Completed();
      completed.setDate(audit.getScheduledDate() != null ? audit.getScheduledDate() : LocalDate.now());
      completed.setSubmittedAt(null);
      completed.setStatus("DRAFT");
    }

    completed.setVarianceReportUrl(varianceUrl);
    completed.setVarianceReportUploadedAt(LocalDateTime.now());
    completed.setVarianceReportUploadedByAuditor(isAuditor);

    if (completedRepo != null) {
      completed = completedRepo.save(completed);
    }
    audit.setCompleted(completed);
    repo.save(audit);

    return getAuditDetails(auditId).orElseThrow();
  }

  @Transactional
  public AuditDetailResponse uploadSignOffCopy(Long auditId, MultipartFile file, String email) throws IOException {
    Audit audit = repo.findById(auditId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit not found: " + auditId));

    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot upload documents to a cancelled audit");
    }

    boolean isPmOrAdmin = SecurityUtils.isCurrentUserPm()
        || SecurityUtils.isCurrentUserBusinessHead();

    boolean isAuditor = !isPmOrAdmin;

    if (isAuditor) {
      List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
      List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
      List<AssignedFreelancer> freelancers = assignedFreelancerRepo.findByAuditIn(List.of(audit));
      boolean isAssigned = (email != null) && (
          emps.stream().anyMatch(ae -> ae.getEmployee() != null && email.equalsIgnoreCase(ae.getEmployee().getEmail()))
          || vars.stream().anyMatch(aa -> aa.getVariable() != null && email.equalsIgnoreCase(aa.getVariable().getEmail()))
          || freelancers.stream().anyMatch(af -> af.getFreelancer() != null && email.equalsIgnoreCase(af.getFreelancer().getEmail()))
      );
      if (!isAssigned) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to upload documents for this audit");
      }
    }

    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file provided");
    }

    String signOffUrl = storageService != null ? storageService.upload(file, "sign-offs") : "sign-offs/" + file.getOriginalFilename();

    Completed completed = audit.getCompleted();
    if (completed == null) {
      completed = new Completed();
      completed.setDate(audit.getScheduledDate() != null ? audit.getScheduledDate() : LocalDate.now());
      completed.setSubmittedAt(null);
      completed.setStatus("DRAFT");
    }

    completed.setSignOffCopyUrl(signOffUrl);
    completed.setSignOffCopyUploadedAt(LocalDateTime.now());
    completed.setSignOffCopyUploadedByAuditor(isAuditor);

    if (completedRepo != null) {
      completed = completedRepo.save(completed);
    }
    audit.setCompleted(completed);
    repo.save(audit);

    return getAuditDetails(auditId).orElseThrow();
  }

  public static String generateAccessToken() {
    return java.util.UUID.randomUUID().toString().replace("-", "");
  }
}
