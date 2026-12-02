package com.adjectus.auditops.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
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
import com.adjectus.auditops.audit.dto.AuditKpisResponse;
import com.adjectus.auditops.audit.dto.AuditResponse;
import com.adjectus.auditops.audit.dto.ScheduledFilters;
import java.util.Collections;
import com.adjectus.auditops.audit.dto.Upcoming;
import com.adjectus.auditops.audit.dto.UpcomingFilters;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorService;
import com.adjectus.auditops.notification.NotificationService;
import com.adjectus.auditops.oyo.address.Address;
import com.adjectus.auditops.oyo.address.AddressRepository;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.oyo.hotel.HotelRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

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
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private StoreRepository storeRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private HotelRepository hotelRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private AddressRepository addressRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private InternalAuditorRepository employeeRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private FreelancerRepository freelancerRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private VendorRepository vendorRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private VariableRepository variableRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private InternalAuditorService internalAuditorService;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private ProjectMgrRepository projectMgrRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private BusinessHeadRepository businessHeadRepo;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private AuditReschedulingRepository auditReschedulingRepo;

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
    cq.select(
        cb.countDistinct(
            root.join("store", JoinType.LEFT)
                .join("brand", JoinType.LEFT)
                .join("client", JoinType.LEFT)
                .get("id")));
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

                  var effectiveCity = aud.getEffectiveCity();
                  return new Upcoming(
                      aud.getId(),
                      aud.getScheduledDate(),
                      aud.getEffectiveLocationCode(),
                      aud.getEffectiveLocationName(),
                      effectiveCity != null ? effectiveCity.getName() : null,
                      aud.getEffectiveClientName(),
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

  public AuditKpisResponse getAuditKpis(Specification<Audit> filterSpec) {
    long pendingCount = countWithKpiSpec(filterSpec, AuditSpecifications.isPendingCompletion());
    long unscheduledCount = countWithKpiSpec(filterSpec, AuditSpecifications.isUnscheduled());
    long unassignedCount = countWithKpiSpec(filterSpec, AuditSpecifications.isUnassigned());
    long todayCount = countWithKpiSpec(filterSpec, AuditSpecifications.isScheduledToday());
    long tomorrowCount = countWithKpiSpec(filterSpec, AuditSpecifications.isScheduledTomorrow());
    long completedCount = countWithKpiSpec(filterSpec, AuditSpecifications.isCompleted());

    return new AuditKpisResponse(
        pendingCount,
        unscheduledCount,
        unassignedCount,
        todayCount,
        tomorrowCount,
        completedCount);
  }

  private long countWithKpiSpec(
      Specification<Audit> filterSpec, Specification<Audit> kpiSpec) {
    return repo.count(filterSpec != null ? filterSpec.and(kpiSpec) : kpiSpec);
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
            billingExplanation,
            audit.getHotel()));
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
    String locName = audit.getEffectiveLocationName();
    String clientName = audit.getEffectiveClientName();
    if (locName != null && clientName != null) {
      storeInfo += " at " + locName + " (" + clientName + ")";
    } else if (locName != null) {
      storeInfo += " at " + locName;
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
    Store store = audit.getStore();
    Hotel hotel = audit.getHotel();

    Set<String> auditMediaUrls = new java.util.LinkedHashSet<>();
    if (storageService != null) {
      if (assignedEmpRepo != null) {
        for (AssignedEmployee ae : assignedEmpRepo.findByAuditIn(List.of(audit))) {
          if (ae.getReachedSelfieUrl() != null) auditMediaUrls.add(ae.getReachedSelfieUrl());
          if (ae.getLeavingSelfieUrl() != null) auditMediaUrls.add(ae.getLeavingSelfieUrl());
        }
      }
      if (assignedAgentRepo != null) {
        for (AssignedAgent aa : assignedAgentRepo.findByAuditIn(List.of(audit))) {
          if (aa.getReachedSelfieUrl() != null) auditMediaUrls.add(aa.getReachedSelfieUrl());
          if (aa.getLeavingSelfieUrl() != null) auditMediaUrls.add(aa.getLeavingSelfieUrl());
        }
      }
      if (assignedFreelancerRepo != null) {
        for (AssignedFreelancer af : assignedFreelancerRepo.findByAuditIn(List.of(audit))) {
          if (af.getReachedSelfieUrl() != null) auditMediaUrls.add(af.getReachedSelfieUrl());
          if (af.getLeavingSelfieUrl() != null) auditMediaUrls.add(af.getLeavingSelfieUrl());
        }
      }
      if (auditSelfieRepo != null) {
        for (AuditSelfie s : auditSelfieRepo.findByAuditIdOrderByCreatedAtAsc(id)) {
          if (s.getSelfieUrl() != null) auditMediaUrls.add(s.getSelfieUrl());
        }
      }
      if (auditQcMediaRepo != null) {
        for (AuditQcMedia m : auditQcMediaRepo.findByAuditIdOrderByCreatedAtAsc(id)) {
          if (m.getMediaUrl() != null) auditMediaUrls.add(m.getMediaUrl());
        }
      }
    }

    if (assignedEmpRepo != null) assignedEmpRepo.deleteByAudit(audit);
    if (assignedAgentRepo != null) assignedAgentRepo.deleteByAudit(audit);
    if (assignedFreelancerRepo != null) assignedFreelancerRepo.deleteByAudit(audit);
    if (auditSelfieRepo != null) auditSelfieRepo.deleteByAudit(audit);
    if (auditQcMediaRepo != null) auditQcMediaRepo.deleteByAudit(audit);

    if (billingRequestRepo != null) {
      billingRequestRepo.findByAuditIdWithItems(id).ifPresent(br -> {
        if (br.getItems() != null && !br.getItems().isEmpty()) {
          if (storageService != null) {
            for (var item : br.getItems()) {
              if (item.getFileUrl() != null) {
                auditMediaUrls.add(item.getFileUrl());
              }
            }
          }
          if (billingItemRepo != null) {
            billingItemRepo.deleteAll(br.getItems());
          }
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

    if (storageService != null) {
      for (String mediaUrl : auditMediaUrls) {
        storageService.delete(mediaUrl);
      }
    }

    if (pi != null && proformaRepo != null) {
      long remainingAudits = repo.countByProforma(pi);
      if (remainingAudits == 0) {
        String invoiceUrl = pi.getInvoiceDocumentUrl();
        String poUrl = pi.getPurchaseOrderDocumentUrl();
        proformaRepo.delete(pi);
        proformaRepo.flush();
        if (storageService != null) {
          if (invoiceUrl != null
              && !invoiceUrl.isBlank()
              && proformaRepo.countByInvoiceDocumentUrl(invoiceUrl) == 0) {
            storageService.delete(invoiceUrl);
          }
          if (poUrl != null
              && !poUrl.isBlank()
              && proformaRepo.countByPurchaseOrderDocumentUrl(poUrl) == 0) {
            storageService.delete(poUrl);
          }
        }
      }
    }

    if (store != null && storeRepo != null) {
      long remainingStoreAudits = repo.countByStore(store);
      if (remainingStoreAudits == 0) {
        storeRepo.delete(store);
        storeRepo.flush();
      }
    }

    if (hotel != null && hotelRepo != null) {
      long remainingHotelAudits = repo.countByHotel(hotel);
      if (remainingHotelAudits == 0) {
        Address addr = hotel.getAddress();
        hotelRepo.delete(hotel);
        hotelRepo.flush();
        if (addr != null && addressRepo != null && hotelRepo.countByAddress(addr) == 0) {
          addressRepo.delete(addr);
        }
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

  @Transactional(rollbackFor = Exception.class)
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

    String oldVarianceUrl = completed.getVarianceReportUrl();
    completed.setVarianceReportUrl(varianceUrl);
    completed.setVarianceReportUploadedAt(LocalDateTime.now());
    completed.setVarianceReportUploadedByAuditor(isAuditor);
    if (storageService != null) {
      storageService.deleteIfReplaced(oldVarianceUrl, varianceUrl);
    }

    if (completedRepo != null) {
      completed = completedRepo.save(completed);
    }
    audit.setCompleted(completed);
    repo.save(audit);

    return getAuditDetails(auditId).orElseThrow();
  }

  @Transactional(rollbackFor = Exception.class)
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

    String oldSignOffUrl = completed.getSignOffCopyUrl();
    completed.setSignOffCopyUrl(signOffUrl);
    completed.setSignOffCopyUploadedAt(LocalDateTime.now());
    completed.setSignOffCopyUploadedByAuditor(isAuditor);
    if (storageService != null) {
      storageService.deleteIfReplaced(oldSignOffUrl, signOffUrl);
    }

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

  private record TimeWindow(
      LocalDateTime start,
      LocalDateTime end,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDate date) {
    boolean overlaps(TimeWindow other) {
      return this.start.isBefore(other.end) && other.start.isBefore(this.end);
    }
  }

  private TimeWindow toTimeWindow(Audit audit) {
    LocalDate date = audit.getScheduledDate();
    LocalTime from = audit.getTimeFrom();
    LocalTime to = audit.getTimeTo();
    LocalDateTime start = LocalDateTime.of(date, from);
    LocalDateTime end =
        to.isBefore(from)
            ? LocalDateTime.of(date.plusDays(1), to)
            : LocalDateTime.of(date, to);
    return new TimeWindow(start, end, from, to, date);
  }

  private void assertNoScheduleOverlap(
      String auditorName,
      Audit existingAudit,
      Set<Long> targetAuditIdSet,
      Map<Long, TimeWindow> targetWindows) {
    if (existingAudit == null
        || existingAudit.getCompleted() != null
        || existingAudit.getCancelled() != null
        || targetAuditIdSet.contains(existingAudit.getId())
        || existingAudit.getScheduledDate() == null
        || existingAudit.getTimeFrom() == null
        || existingAudit.getTimeTo() == null) {
      return;
    }
    TimeWindow existingWindow = toTimeWindow(existingAudit);
    for (TimeWindow targetWindow : targetWindows.values()) {
      if (targetWindow.overlaps(existingWindow)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Auditor '"
                + auditorName
                + "' already has an audit assigned between "
                + existingAudit.getTimeFrom()
                + " and "
                + existingAudit.getTimeTo()
                + " on "
                + existingAudit.getScheduledDate()
                + ".");
      }
    }
  }

  private Specification<Audit> applyBhScope(Specification<Audit> spec, Long pmId, Boolean isOyo) {
    if (SecurityUtils.isCurrentUserBusinessHead()) {
      if (pmId != null) {
        spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
      }
      if (Boolean.TRUE.equals(isOyo)) {
        spec = spec.and(AuditSpecifications.isOyoPool());
      } else if (Boolean.FALSE.equals(isOyo)) {
        spec = spec.and(Specification.not(AuditSpecifications.isOyoPool()));
      }
    }
    return spec;
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit assignAuditors(
      Long id,
      List<Long> employeeIds,
      List<Long> vendorIds,
      List<Long> variableIds,
      List<Long> freelancerIds,
      LocalTime timeFrom,
      LocalTime timeTo) {
    List<Audit> audits =
        assignAuditorsBulk(
            List.of(id), employeeIds, vendorIds, variableIds, freelancerIds, timeFrom, timeTo);
    return audits.get(0);
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> assignAuditorsBulk(
      List<Long> auditIds,
      List<Long> employeeIds,
      List<Long> vendorIds,
      List<Long> variableIds,
      List<Long> freelancerIds,
      LocalTime timeFrom,
      LocalTime timeTo) {
    if (auditIds == null || auditIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to assign.");
    }

    List<Long> distinctAuditIds = auditIds.stream().filter(Objects::nonNull).distinct().toList();
    if (distinctAuditIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to assign.");
    }
    if (distinctAuditIds.size() > 1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Bulk assigning auditors is not supported. Please assign auditors to audits individually.");
    }

    List<Audit> targetAudits = new ArrayList<>();
    for (Long auditId : distinctAuditIds) {
      Audit audit =
          repo.findById(auditId)
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.BAD_REQUEST, "Audit with given id not found: " + auditId));
      if (audit.getCancelled() != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot assign auditors to a cancelled audit.");
      }
      if (audit.getCompleted() != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Cannot assign auditors to a completed audit.");
      }
      if (audit.getScheduledDate() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit does not have a scheduled date.");
      }
      targetAudits.add(audit);
    }

    if (timeFrom != null && timeTo != null && timeTo.equals(timeFrom)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Departure time cannot be the same as arrival time.");
    }

    List<Long> distinctEmployeeIds =
        employeeIds != null ? employeeIds.stream().filter(Objects::nonNull).distinct().toList() : List.of();
    List<Long> distinctFreelancerIds =
        freelancerIds != null ? freelancerIds.stream().filter(Objects::nonNull).distinct().toList() : List.of();
    List<Long> distinctVendorIds =
        vendorIds != null ? vendorIds.stream().filter(Objects::nonNull).distinct().toList() : List.of();
    List<Long> distinctVariableIds =
        variableIds != null
            ? new ArrayList<>(variableIds.stream().filter(Objects::nonNull).distinct().toList())
            : new ArrayList<>();

    if (distinctVendorIds.isEmpty() && !distinctVariableIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please select a vendor if assigning variables.");
    }
    if (!distinctVendorIds.isEmpty() && distinctVariableIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please select a variable if choosing a vendor.");
    }
    if (distinctEmployeeIds.isEmpty() && distinctFreelancerIds.isEmpty() && distinctVendorIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Either internal employees or a vendor (or freelancers) must be assigned for auditing.");
    }

    List<InternalAuditor> employees = List.of();
    if (!distinctEmployeeIds.isEmpty()) {
      employees = new ArrayList<>(employeeRepo.findByIdIn(distinctEmployeeIds));
      if (employees.size() < distinctEmployeeIds.size()
          && projectMgrRepo != null
          && internalAuditorService != null) {
        Set<Long> foundIds = employees.stream().map(InternalAuditor::getId).collect(Collectors.toSet());
        List<Long> missingIds = distinctEmployeeIds.stream().filter(id -> !foundIds.contains(id)).toList();
        for (ProjectManager pm : projectMgrRepo.findByIdIn(missingIds)) {
          InternalAuditor ia = internalAuditorService.ensureInternalAuditorForPm(pm);
          if (ia != null && !foundIds.contains(ia.getId())) {
            employees.add(ia);
            foundIds.add(ia.getId());
          }
        }
      }
      if (employees.size() < distinctEmployeeIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these employees do not exist");
      }
    }

    List<Freelancer> freelancers = List.of();
    if (!distinctFreelancerIds.isEmpty()) {
      freelancers = freelancerRepo.findByIdIn(distinctFreelancerIds);
      if (freelancers.size() < distinctFreelancerIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these freelancers do not exist");
      }
    }

    List<Vendor> vendors = List.of();
    List<Variable> variables = List.of();
    if (!distinctVendorIds.isEmpty()) {
      vendors = vendorRepo.findAllById(distinctVendorIds);
      if (vendors.size() < distinctVendorIds.size()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Some vendors not found");
      }
      List<Variable> resolvedVariables =
          new ArrayList<>(distinctVariableIds.isEmpty() ? List.of() : variableRepo.findByIdIn(distinctVariableIds));
      if (resolvedVariables.size() < distinctVariableIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these variables do not exist.");
      }
      Set<Long> vendorIdSet = new HashSet<>(distinctVendorIds);
      if (!resolvedVariables.stream()
          .allMatch(vari -> vari.getVendor() != null && vendorIdSet.contains(vari.getVendor().getId()))) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "At least one of these variables does not belong to the selected vendor(s).");
      }
      Set<Long> representedVendorIds =
          resolvedVariables.stream()
              .map(v -> v.getVendor() != null ? v.getVendor().getId() : null)
              .filter(Objects::nonNull)
              .collect(Collectors.toSet());
      for (Long vId : distinctVendorIds) {
        if (!representedVendorIds.contains(vId)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Please select at least one employee for each selected vendor.");
        }
      }
      variables = resolvedVariables;
    }

    if (timeFrom != null && timeTo != null) {
      Map<Long, TimeWindow> targetWindows = new HashMap<>();
      for (Audit audit : targetAudits) {
        LocalDate date = audit.getScheduledDate();
        LocalDateTime start = LocalDateTime.of(date, timeFrom);
        LocalDateTime end =
            timeTo.isBefore(timeFrom)
                ? LocalDateTime.of(date.plusDays(1), timeTo)
                : LocalDateTime.of(date, timeTo);
        targetWindows.put(audit.getId(), new TimeWindow(start, end, timeFrom, timeTo, date));
      }

      Set<Long> targetAuditIdSet = new HashSet<>(distinctAuditIds);
      if (!employees.isEmpty()) {
        List<AssignedEmployee> existingEmps = assignedEmpRepo.findByAuditCompletedIsNull();
        for (InternalAuditor emp : employees) {
          for (AssignedEmployee ae : existingEmps) {
            if (ae.getEmployee() != null && ae.getEmployee().getId().equals(emp.getId())) {
              assertNoScheduleOverlap(emp.getName(), ae.getAudit(), targetAuditIdSet, targetWindows);
            }
          }
        }
      }
      if (!freelancers.isEmpty()) {
        List<AssignedFreelancer> existingFls = assignedFreelancerRepo.findByAuditCompletedIsNull();
        for (Freelancer fl : freelancers) {
          for (AssignedFreelancer af : existingFls) {
            if (af.getFreelancer() != null && af.getFreelancer().getId().equals(fl.getId())) {
              assertNoScheduleOverlap(fl.getName(), af.getAudit(), targetAuditIdSet, targetWindows);
            }
          }
        }
      }
      if (!variables.isEmpty()) {
        List<AssignedAgent> existingVars = assignedAgentRepo.findByAuditCompletedIsNull();
        for (Variable v : variables) {
          for (AssignedAgent av : existingVars) {
            if (av.getVariable() != null && av.getVariable().getId().equals(v.getId())) {
              assertNoScheduleOverlap(v.getName(), av.getAudit(), targetAuditIdSet, targetWindows);
            }
          }
        }
      }
    }

    List<Audit> savedAudits = new ArrayList<>();
    for (Audit audit : targetAudits) {
      assignedEmpRepo.deleteByAudit(audit);
      assignedFreelancerRepo.deleteByAudit(audit);
      assignedAgentRepo.deleteByAudit(audit);
      assignedEmpRepo.flush();
      assignedFreelancerRepo.flush();
      assignedAgentRepo.flush();

      if (!employees.isEmpty()) {
        List<AssignedEmployee> assignedEmps = new ArrayList<>();
        for (InternalAuditor employee : employees) {
          AssignedEmployee ae = new AssignedEmployee();
          ae.setAudit(audit);
          ae.setEmployee(employee);
          assignedEmps.add(ae);
        }
        assignedEmpRepo.saveAll(assignedEmps);
      }
      if (!freelancers.isEmpty()) {
        List<AssignedFreelancer> assignedFreelancers = new ArrayList<>();
        for (Freelancer freelancer : freelancers) {
          AssignedFreelancer af = new AssignedFreelancer();
          af.setAudit(audit);
          af.setFreelancer(freelancer);
          assignedFreelancers.add(af);
        }
        assignedFreelancerRepo.saveAll(assignedFreelancers);
      }
      if (!variables.isEmpty()) {
        List<AssignedAgent> assignedVars = new ArrayList<>();
        for (Variable variable : variables) {
          AssignedAgent av = new AssignedAgent();
          av.setAudit(audit);
          av.setVariable(variable);
          assignedVars.add(av);
        }
        assignedAgentRepo.saveAll(assignedVars);
      }

      audit.setTimeFrom(timeFrom);
      audit.setTimeTo(timeTo);
      audit.setAssignedAt(LocalDateTime.now());
      savedAudits.add(repo.save(audit));
    }

    log.info(
        "Assigned auditors to {} audit(s): {} employee(s) {}, {} freelancer(s) {}, {} vendor(s) {}, {} variable(s) {}",
        savedAudits.size(),
        employees.size(),
        distinctEmployeeIds,
        freelancers.size(),
        distinctFreelancerIds,
        vendors.size(),
        distinctVendorIds,
        variables.size(),
        distinctVariableIds);

    sendAuditAssignmentNotificationsBulk(savedAudits, employees, variables, freelancers);
    return savedAudits;
  }

  private void sendAuditAssignmentNotificationsBulk(
      List<Audit> audits,
      List<InternalAuditor> employees,
      List<Variable> variables,
      List<Freelancer> freelancers) {
    if (notificationService == null || audits == null || audits.isEmpty()) {
      return;
    }

    Set<String> recipientEmails = new HashSet<>();
    if (employees != null) {
      for (InternalAuditor emp : employees) {
        if (emp != null && emp.getEmail() != null && !emp.getEmail().isBlank()) {
          recipientEmails.add(emp.getEmail().toLowerCase().trim());
        }
      }
    }
    if (variables != null) {
      for (Variable var : variables) {
        if (var != null && var.getEmail() != null && !var.getEmail().isBlank()) {
          recipientEmails.add(var.getEmail().toLowerCase().trim());
        }
      }
    }
    if (freelancers != null) {
      for (Freelancer f : freelancers) {
        if (f != null && f.getEmail() != null && !f.getEmail().isBlank()) {
          recipientEmails.add(f.getEmail().toLowerCase().trim());
        }
      }
    }
    if (recipientEmails.isEmpty()) {
      return;
    }

    int auditCount = audits.size();
    String title;
    String message;
    if (auditCount == 1) {
      Audit audit = audits.get(0);
      String storeInfo = "an upcoming audit";
      String locName = audit.getEffectiveLocationName();
      String clientName = audit.getEffectiveClientName();
      if (locName != null && clientName != null) {
        storeInfo = locName + " (" + clientName + ")";
      } else if (locName != null) {
        storeInfo = locName;
      }
      String dateStr =
          audit.getScheduledDate() != null
              ? audit.getScheduledDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
              : "an upcoming date";
      title = "New Audit Assigned";
      message = "You have been assigned to audit " + storeInfo + " scheduled on " + dateStr + ".";
    } else {
      title = "New Audits Assigned";
      message = "You have been assigned to " + auditCount + " audits.";
    }

    for (String email : recipientEmails) {
      try {
        notificationService.createNotification(
            email, "ROLE_AUDITOR", title, message, "AUDIT", "/auditor/upcoming");
        log.info("Sent assignment notification (count={}) to auditor email: {}", auditCount, email);
      } catch (Exception e) {
        log.error("Failed to create audit assignment notification for {}: {}", email, e.getMessage());
      }
    }
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit unassignAudit(Long id) {
    Audit audit =
        repo.findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audit not found"));
    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot modify a cancelled audit.");
    }
    if (audit.getCompleted() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot modify a completed audit.");
    }
    assignedEmpRepo.deleteByAudit(audit);
    assignedFreelancerRepo.deleteByAudit(audit);
    assignedAgentRepo.deleteByAudit(audit);
    assignedEmpRepo.flush();
    assignedFreelancerRepo.flush();
    assignedAgentRepo.flush();
    audit.setAssignedAt(null);
    return repo.save(audit);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setScheduledDate(Long id, LocalDate scheduledDate, String reason) {
    Audit audit =
        repo.findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audit not found"));
    if (audit.getCancelled() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot reschedule a cancelled audit.");
    }
    if (audit.getCompleted() != null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot reschedule a completed audit.");
    }
    if (scheduledDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide a scheduled date.");
    }
    if (!scheduledDate.isAfter(LocalDate.now())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Scheduled date must be after the current date.");
    }
    LocalDate prevDate = audit.getScheduledDate();
    boolean isReschedule = (prevDate != null && !prevDate.equals(scheduledDate));
    if (isReschedule && (reason == null || reason.trim().isEmpty())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Reason for rescheduling is required.");
    }

    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(audit));
    List<AssignedFreelancer> freelancers = assignedFreelancerRepo.findByAuditIn(List.of(audit));

    audit.setScheduledDate(scheduledDate);
    Audit saved = repo.save(audit);
    log.info("Audit ID {} rescheduled to {} (previous date: {})", id, scheduledDate, prevDate);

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

    if (prevDate != null
        && !prevDate.equals(scheduledDate)
        && (!emps.isEmpty() || !vars.isEmpty() || !freelancers.isEmpty())) {
      sendAuditRescheduledNotificationsBulk(List.of(saved), emps, vars, freelancers, scheduledDate);
    }

    return saved;
  }

  public Page<AuditRescheduling> getAuditReschedulings(
      Specification<AuditRescheduling> spec, Pageable pageable) {
    if (auditReschedulingRepo == null) {
      return Page.empty();
    }
    return auditReschedulingRepo.findAll(spec, pageable);
  }

  public List<AuditRescheduling> getAuditReschedulingsByAuditId(Long auditId) {
    if (auditReschedulingRepo == null || auditId == null) {
      return List.of();
    }
    return auditReschedulingRepo.findByAuditIdOrderByRescheduledAtDesc(auditId);
  }

  public Optional<AuditRescheduling> getAuditReschedulingById(Long id) {
    if (auditReschedulingRepo == null || id == null) {
      return Optional.empty();
    }
    return auditReschedulingRepo.findById(id);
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

  private void sendAuditRescheduledNotificationsBulk(
      List<Audit> audits,
      List<AssignedEmployee> emps,
      List<AssignedAgent> vars,
      List<AssignedFreelancer> freelancers,
      LocalDate newDate) {
    if (notificationService == null || audits == null || audits.isEmpty()) {
      return;
    }

    String formattedNewDate = newDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
    Map<String, List<Audit>> auditsByAuditorEmail = new HashMap<>();
    if (emps != null) {
      for (AssignedEmployee ae : emps) {
        if (ae.getEmployee() != null
            && ae.getEmployee().getEmail() != null
            && !ae.getEmployee().getEmail().isBlank()) {
          auditsByAuditorEmail
              .computeIfAbsent(ae.getEmployee().getEmail().toLowerCase().trim(), k -> new ArrayList<>())
              .add(ae.getAudit());
        }
      }
    }
    if (vars != null) {
      for (AssignedAgent av : vars) {
        if (av.getVariable() != null
            && av.getVariable().getEmail() != null
            && !av.getVariable().getEmail().isBlank()) {
          auditsByAuditorEmail
              .computeIfAbsent(av.getVariable().getEmail().toLowerCase().trim(), k -> new ArrayList<>())
              .add(av.getAudit());
        }
      }
    }
    if (freelancers != null) {
      for (AssignedFreelancer af : freelancers) {
        if (af.getFreelancer() != null
            && af.getFreelancer().getEmail() != null
            && !af.getFreelancer().getEmail().isBlank()) {
          auditsByAuditorEmail
              .computeIfAbsent(
                  af.getFreelancer().getEmail().toLowerCase().trim(), k -> new ArrayList<>())
              .add(af.getAudit());
        }
      }
    }

    for (Map.Entry<String, List<Audit>> entry : auditsByAuditorEmail.entrySet()) {
      String recipientEmail = entry.getKey();
      List<Audit> affectedAudits = entry.getValue().stream().distinct().toList();
      int count = affectedAudits.size();

      String title;
      String message;
      if (count == 1) {
        Audit singleAudit = affectedAudits.get(0);
        String storeInfo = "Audit #" + singleAudit.getId();
        String locName = singleAudit.getEffectiveLocationName();
        String clientName = singleAudit.getEffectiveClientName();
        if (locName != null && clientName != null) {
          storeInfo += " at " + locName + " (" + clientName + ")";
        } else if (locName != null) {
          storeInfo += " at " + locName;
        }
        title = "Audit #" + singleAudit.getId() + " Rescheduled";
        message = storeInfo + " has been rescheduled to " + formattedNewDate + ".";
      } else {
        title = "Assigned Audits Rescheduled";
        message = count + " of your assigned audits have been rescheduled to " + formattedNewDate + ".";
      }

      notificationService.createNotification(
          recipientEmail, "ROLE_AUDITOR", title, message, "WARNING", "/auditor/upcoming");
      log.info("Sent reschedule notification to auditor '{}' for {} audit(s)", recipientEmail, count);
    }
  }

  public Long getUnassignedCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = applyBhScope(AuditSpecifications.isUnassigned(), pmId, isOyo);
    return repo.count(spec);
  }

  public Long getUnassignedCount(ScheduledFilters filters) {
    boolean isMissed = filters != null && Boolean.TRUE.equals(filters.missed());
    Specification<Audit> spec =
        Specification.where(
            isMissed
                ? AuditSpecifications.isScheduledMissed()
                : AuditSpecifications.isUnassigned());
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
        spec = spec.and(AuditSpecifications.hasScheduledDateBetween(filters.effectiveDateRange()));
      }
      if (filters.q() != null && !filters.q().isBlank()) {
        String q = filters.q().trim();
        spec =
            spec.and(
                Specification.where(AuditSpecifications.hasStoreNameLike(q))
                    .or(AuditSpecifications.hasClientNameLike(q)));
      }
      spec = applyBhScope(spec, filters.pmId(), filters.isOyo());
    }
    return repo.count(spec);
  }

  public Long getUnassignedWithin2Days(Long pmId, Boolean isOyo) {
    Specification<Audit> spec =
        applyBhScope(
            AuditSpecifications.isScheduledFuture().and(AuditSpecifications.isScheduledWithin2Days()),
            pmId,
            isOyo);
    return repo.count(spec);
  }

  public Long getUnscheduledCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = applyBhScope(AuditSpecifications.isUnscheduled(), pmId, isOyo);
    return repo.count(spec);
  }

  public Long getUnscheduledFor7Days(Long pmId, Boolean isOyo) {
    Specification<Audit> spec =
        applyBhScope(
            AuditSpecifications.isUnscheduled().and(AuditSpecifications.wasRequested7DaysAgo()),
            pmId,
            isOyo);
    return repo.count(spec);
  }

  public Long getRescheduledAuditsCount(Long pmId, DateRange dateRange, Boolean isOyo) {
    Specification<Audit> spec =
        AuditSpecifications.isRescheduled().and(AuditSpecifications.isPendingCompletion());
    if (dateRange != null && (dateRange.from() != null || dateRange.to() != null)) {
      spec = spec.and(AuditSpecifications.hasScheduledDateBetween(dateRange));
    }
    if (SecurityUtils.isCurrentUserBusinessHead()) {
      spec = applyBhScope(spec, pmId, isOyo);
    } else {
      spec = spec.and(AuditSpecifications.scopeToCurrentUser());
    }
    return repo.count(spec);
  }
}
