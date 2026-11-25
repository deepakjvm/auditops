package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.audit.dto.AllocatedFilters;
import com.adjectus.auditops.audit.dto.AuditSummaryResponse;
import com.adjectus.auditops.audit.dto.AuditWithAuditors;
import com.adjectus.auditops.audit.dto.ScheduledFilters;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.notification.NotificationService;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.adjectus.auditops.vendor.dto.AvailableVendorDto;

import java.time.LocalTime;
import java.util.Comparator;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorService;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;

@Slf4j
@Service
public class ScheduledService {
  private final AuditRepository repo;
  private final InternalAuditorRepository employeeRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final FreelancerRepository freelancerRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final AssignedVendorRepository assignedVendorRepo;
  private final AuditService auditService;
  private final NotificationService notificationService;
  private final InternalAuditorService internalAuditorService;
  private final ProjectMgrRepository projectMgrRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private final AuditReschedulingRepository auditReschedulingRepo;
  private final com.adjectus.auditops.vendor.VariableService variableService;

  @org.springframework.beans.factory.annotation.Autowired
  public ScheduledService(
      AuditRepository auditRepository,
      InternalAuditorRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository,
      FreelancerRepository freelancerRepository,
      AssignedFreelancerRepository assignedFreelancerRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      AssignedVarRepository assignedVarRepository,
      AssignedVendorRepository assignedVendorRepository,
      AuditService auditService,
      NotificationService notificationService,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          InternalAuditorService internalAuditorService,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          BusinessHeadRepository businessHeadRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          AuditReschedulingRepository auditReschedulingRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          com.adjectus.auditops.vendor.VariableService variableService) {
    this.repo = auditRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.freelancerRepo = freelancerRepository;
    this.assignedFreelancerRepo = assignedFreelancerRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.assignedVarRepo = assignedVarRepository;
    this.assignedVendorRepo = assignedVendorRepository;
    this.auditService = auditService;
    this.notificationService = notificationService;
    this.internalAuditorService = internalAuditorService;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
    this.auditReschedulingRepo = auditReschedulingRepo;
    this.variableService = variableService;
  }

  public ScheduledService(
      AuditRepository auditRepository,
      InternalAuditorRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository,
      FreelancerRepository freelancerRepository,
      AssignedFreelancerRepository assignedFreelancerRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      AssignedVarRepository assignedVarRepository,
      AssignedVendorRepository assignedVendorRepository,
      AuditService auditService,
      NotificationService notificationService) {
    this(
        auditRepository,
        employeeRepository,
        assignedEmpRepository,
        freelancerRepository,
        assignedFreelancerRepository,
        vendorRepository,
        variableRepository,
        assignedVarRepository,
        assignedVendorRepository,
        auditService,
        notificationService,
        null,
        null,
        null,
        null,
        null);
  }

  public AuditSummaryResponse getAggregates(ScheduledFilters filters) {
    boolean isMissed = filters != null && Boolean.TRUE.equals(filters.missed());
    Specification<Audit> spec =
        Specification.where(
            isMissed
                ? AuditSpecifications.isScheduledMissed()
                : AuditSpecifications.isScheduledFuture());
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
    LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);
    return repo.getScheduledClientLi(
        clientQry != null ? clientQry : "",
        tenMinutesAgo,
        auditService.getCurrentPmEmailOrNull(),
        pageable);
  }

  public Page<Audit> getAll(ScheduledFilters filters, Pageable pageable) {
    boolean isMissed = filters != null && Boolean.TRUE.equals(filters.missed());
    Specification<Audit> spec =
        Specification.where(
                isMissed
                    ? AuditSpecifications.isScheduledMissed()
                    : AuditSpecifications.isScheduledFuture())
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(AuditSpecifications.hasClientId(filters != null ? filters.clientId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveDateRange() : null));
    if (SecurityUtils.isCurrentUserBusinessHead() && filters != null && filters.pmId() != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(filters.pmId()));
    }
    return repo.findAll(spec, pageable);
  }

  private record TimeWindow(
      LocalDateTime start,
      LocalDateTime end,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDate date) {
    public boolean overlaps(TimeWindow other) {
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

  private Set<LocalDate> resolveTargetDates(List<Long> targetAuditIds, LocalDate targetDate) {
    Set<LocalDate> targetDates = new HashSet<>();
    if (targetDate != null) {
      targetDates.add(targetDate);
    }
    if (targetAuditIds != null && !targetAuditIds.isEmpty()) {
      List<Audit> targetAudits = repo.findAllById(targetAuditIds);
      for (Audit ta : targetAudits) {
        if (ta.getScheduledDate() != null) {
          targetDates.add(ta.getScheduledDate());
        }
      }
    }
    return targetDates;
  }

  private boolean doesAuditTouchDates(Audit audit, Set<LocalDate> targetDates) {
    if (audit == null || audit.getScheduledDate() == null || targetDates.isEmpty()) {
      return false;
    }
    LocalDate date = audit.getScheduledDate();
    if (targetDates.contains(date)) {
      return true;
    }
    boolean isNight =
        (audit.getStore() != null && audit.getStore().getShift() == Shift.NIGHT_SHIFT)
            || (audit.getTimeFrom() != null
                && audit.getTimeTo() != null
                && audit.getTimeTo().isBefore(audit.getTimeFrom()));
    if (isNight && targetDates.contains(date.plusDays(1))) {
      return true;
    }
    return false;
  }

  public List<InternalAuditor> getFreeEmployees() {
    return getFreeEmployees(null, null);
  }

  public List<InternalAuditor> getFreeEmployees(List<Long> targetAuditIds, LocalDate targetDate) {
    if (internalAuditorService != null) {
      internalAuditorService.syncProjectManagers();
    }
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditCompletedIsNull();
    Set<Long> busyEmployeeIds = new HashSet<>();

    for (AssignedEmployee ae : assignedEmps) {
      Audit audit = ae.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (doesAuditTouchDates(audit, targetDates)) {
        if (ae.getEmployee() != null) {
          busyEmployeeIds.add(ae.getEmployee().getId());
        }
      }
    }

    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    List<InternalAuditor> all =
        employeeRepo.findAll(Sort.by("name").ascending()).stream()
            .filter(emp -> emp.getActive() == null || emp.getActive())
            .filter(
                emp -> {
                  if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(emp.getIsOyo());
                  if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(emp.getIsOyo());
                  return true;
                })
            .toList();
    for (InternalAuditor emp : all) {
      emp.setAuditingThatDay(busyEmployeeIds.contains(emp.getId()));
    }
    return all;
  }

  public List<Freelancer> getFreeFreelancers() {
    return getFreeFreelancers(null, null);
  }

  public List<Freelancer> getFreeFreelancers(List<Long> targetAuditIds, LocalDate targetDate) {
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<AssignedFreelancer> assignedFreelancers =
        assignedFreelancerRepo.findByAuditCompletedIsNull();
    Set<Long> busyFreelancerIds = new HashSet<>();

    for (AssignedFreelancer af : assignedFreelancers) {
      Audit audit = af.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (doesAuditTouchDates(audit, targetDates)) {
        if (af.getFreelancer() != null) {
          busyFreelancerIds.add(af.getFreelancer().getId());
        }
      }
    }

    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    List<Freelancer> all =
        freelancerRepo.findAll(Sort.by("name").ascending()).stream()
            .filter(fl -> fl.getActive() == null || fl.getActive())
            .filter(
                fl -> {
                  if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(fl.getIsOyo());
                  if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(fl.getIsOyo());
                  return true;
                })
            .toList();
    for (Freelancer fl : all) {
      fl.setAuditingThatDay(busyFreelancerIds.contains(fl.getId()));
    }
    return all;
  }

  public List<Freelancer> getFreelancersByIds(List<Long> ids) {
    return getFreelancersByIds(ids, null, null);
  }

  public List<Freelancer> getFreelancersByIds(
      List<Long> ids, List<Long> targetAuditIds, LocalDate targetDate) {
    List<Freelancer> fls = new ArrayList<>(freelancerRepo.findByIdIn(ids));
    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    if (oyoFilter != null) {
      fls =
          fls.stream()
              .filter(
                  fl ->
                      Boolean.TRUE.equals(oyoFilter)
                          ? Boolean.TRUE.equals(fl.getIsOyo())
                          : !Boolean.TRUE.equals(fl.getIsOyo()))
              .collect(Collectors.toCollection(ArrayList::new));
    }
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    if (!targetDates.isEmpty()) {
      Set<Long> targetAuditIdSet =
          targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();
      List<AssignedFreelancer> assignedFls = assignedFreelancerRepo.findByAuditCompletedIsNull();
      Set<Long> busyIds = new HashSet<>();
      for (AssignedFreelancer af : assignedFls) {
        Audit audit = af.getAudit();
        if (audit == null || audit.getCompleted() != null || audit.getCancelled() != null) continue;
        if (targetAuditIdSet.contains(audit.getId())) continue;
        if (doesAuditTouchDates(audit, targetDates) && af.getFreelancer() != null) {
          busyIds.add(af.getFreelancer().getId());
        }
      }
      for (Freelancer fl : fls) {
        fl.setAuditingThatDay(busyIds.contains(fl.getId()));
      }
    }
    return fls;
  }

  public Optional<Freelancer> getFreelancer(Long id) {
    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    return freelancerRepo
        .findById(id)
        .filter(
            fl -> {
              if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(fl.getIsOyo());
              if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(fl.getIsOyo());
              return true;
            });
  }

  public List<Variable> getFreeVariables(Long vendorId) {
    return getFreeVariables(vendorId != null ? List.of(vendorId) : List.of(), null, null);
  }

  public List<Variable> getFreeVariables(
      Long vendorId, List<Long> targetAuditIds, LocalDate targetDate) {
    return getFreeVariables(
        vendorId != null ? List.of(vendorId) : List.of(), targetAuditIds, targetDate);
  }

  public List<Variable> getFreeVariables(List<Long> vendorIds) {
    return getFreeVariables(vendorIds, null, null);
  }

  public List<Variable> getFreeVariables(
      List<Long> vendorIds, List<Long> targetAuditIds, LocalDate targetDate) {
    if (vendorIds == null || vendorIds.isEmpty()) {
      return List.of();
    }
    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    List<Vendor> vendors =
        vendorRepo.findAllById(vendorIds).stream()
            .filter(v -> v.getActive() == null || v.getActive())
            .filter(
                v -> {
                  if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(v.getIsOyo());
                  if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(v.getIsOyo());
                  return true;
                })
            .toList();
    if (vendors.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor with given id not found.");
    }

    if (variableService != null) {
      for (Vendor v : vendors) {
        variableService.ensureVariableForVendor(v);
      }
    }

    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<Variable> vendorVariables = variableRepo.findByVendorIdIn(vendorIds);
    List<AssignedVariable> assignedVars =
        assignedVarRepo.findByVariableInAndAuditCompletedIsNull(vendorVariables);

    Set<Long> busyVariableIds = new HashSet<>();
    for (AssignedVariable av : assignedVars) {
      Audit audit = av.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (doesAuditTouchDates(audit, targetDates)) {
        if (av.getVariable() != null) {
          busyVariableIds.add(av.getVariable().getId());
        }
      }
    }

    vendorVariables.sort(
        Comparator.comparing(v -> v.getName() != null ? v.getName().toLowerCase() : ""));
    for (Variable v : vendorVariables) {
      v.setAuditingThatDay(busyVariableIds.contains(v.getId()));
    }
    return vendorVariables;
  }

  public List<AvailableVendorDto> getAvailableVendors() {
    return getAvailableVendors(null, null);
  }

  public List<AvailableVendorDto> getAvailableVendors(
      List<Long> targetAuditIds, LocalDate targetDate) {
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditCompletedIsNull();
    Set<Long> busyVariableIds = new HashSet<>();

    for (AssignedVariable av : assignedVars) {
      Audit audit = av.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (doesAuditTouchDates(audit, targetDates)) {
        if (av.getVariable() != null) {
          busyVariableIds.add(av.getVariable().getId());
        }
      }
    }

    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    List<Vendor> allVendors =
        vendorRepo.findAll(Sort.by("name").ascending()).stream()
            .filter(v -> v.getActive() == null || v.getActive())
            .filter(
                v -> {
                  if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(v.getIsOyo());
                  if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(v.getIsOyo());
                  return true;
                })
            .toList();
    List<Variable> allVariables = variableRepo.findAll();

    Map<Long, Integer> totalVarsByVendor = new HashMap<>();
    Map<Long, Integer> freeVarsByVendor = new HashMap<>();

    for (Variable v : allVariables) {
      if (v.getVendor() != null && v.getVendor().getId() != null) {
        Long vId = v.getVendor().getId();
        totalVarsByVendor.put(vId, totalVarsByVendor.getOrDefault(vId, 0) + 1);
        if (!busyVariableIds.contains(v.getId())) {
          freeVarsByVendor.put(vId, freeVarsByVendor.getOrDefault(vId, 0) + 1);
        }
      }
    }

    List<AvailableVendorDto> result = new ArrayList<>();
    for (Vendor vendor : allVendors) {
      int freeCount = freeVarsByVendor.getOrDefault(vendor.getId(), 0);
      int totalCount = totalVarsByVendor.getOrDefault(vendor.getId(), 0);
      result.add(
          new AvailableVendorDto(
              vendor.getId(), vendor.getName(), vendor.getPhoneNum(), freeCount, totalCount));
    }

    return result;
  }

  public Optional<AvailableVendorDto> getAvailableVendor(Long vendorId) {
    return getAvailableVendor(vendorId, null, null);
  }

  public Optional<AvailableVendorDto> getAvailableVendor(
      Long vendorId, List<Long> targetAuditIds, LocalDate targetDate) {
    return getAvailableVendors(targetAuditIds, targetDate).stream()
        .filter(v -> v.id().equals(vendorId))
        .findFirst();
  }

  public List<InternalAuditor> getEmployeesByIds(List<Long> ids) {
    return getEmployeesByIds(ids, null, null);
  }

  public List<InternalAuditor> getEmployeesByIds(
      List<Long> ids, List<Long> targetAuditIds, LocalDate targetDate) {
    List<InternalAuditor> emps = new ArrayList<>(employeeRepo.findByIdIn(ids));
    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    if (oyoFilter != null) {
      emps =
          emps.stream()
              .filter(
                  emp ->
                      Boolean.TRUE.equals(oyoFilter)
                          ? Boolean.TRUE.equals(emp.getIsOyo())
                          : !Boolean.TRUE.equals(emp.getIsOyo()))
              .collect(Collectors.toCollection(ArrayList::new));
    }
    if (emps.size() < ids.size() && projectMgrRepo != null && internalAuditorService != null) {
      Set<Long> foundIds = emps.stream().map(InternalAuditor::getId).collect(Collectors.toSet());
      List<Long> missingIds = ids.stream().filter(id -> !foundIds.contains(id)).toList();
      List<ProjectManager> pms = projectMgrRepo.findByIdIn(missingIds);
      for (ProjectManager pm : pms) {
        InternalAuditor ia = internalAuditorService.ensureInternalAuditorForPm(pm);
        if (ia != null && !foundIds.contains(ia.getId())) {
          emps.add(ia);
          foundIds.add(ia.getId());
        }
      }
    }
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    if (!targetDates.isEmpty()) {
      Set<Long> targetAuditIdSet =
          targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();
      List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditCompletedIsNull();
      Set<Long> busyIds = new HashSet<>();
      for (AssignedEmployee ae : assignedEmps) {
        Audit audit = ae.getAudit();
        if (audit == null || audit.getCompleted() != null || audit.getCancelled() != null) continue;
        if (targetAuditIdSet.contains(audit.getId())) continue;
        if (doesAuditTouchDates(audit, targetDates) && ae.getEmployee() != null) {
          busyIds.add(ae.getEmployee().getId());
        }
      }
      for (InternalAuditor emp : emps) {
        emp.setAuditingThatDay(busyIds.contains(emp.getId()));
      }
    }
    return emps;
  }

  public List<Variable> getVariablesByIds(List<Long> ids) {
    return getVariablesByIds(ids, null, null);
  }

  public List<Variable> getVariablesByIds(
      List<Long> ids, List<Long> targetAuditIds, LocalDate targetDate) {
    List<Variable> vars = variableRepo.findByIdIn(ids);
    Set<LocalDate> targetDates = resolveTargetDates(targetAuditIds, targetDate);
    if (!targetDates.isEmpty()) {
      Set<Long> targetAuditIdSet =
          targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();
      List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditCompletedIsNull();
      Set<Long> busyIds = new HashSet<>();
      for (AssignedVariable av : assignedVars) {
        Audit audit = av.getAudit();
        if (audit == null || audit.getCompleted() != null || audit.getCancelled() != null) continue;
        if (targetAuditIdSet.contains(audit.getId())) continue;
        if (doesAuditTouchDates(audit, targetDates) && av.getVariable() != null) {
          busyIds.add(av.getVariable().getId());
        }
      }
      for (Variable v : vars) {
        v.setAuditingThatDay(busyIds.contains(v.getId()));
      }
    }
    return vars;
  }

  public Optional<InternalAuditor> getEmployee(Long id) {
    Boolean oyoFilter = SecurityUtils.getOyoPmFilter();
    return employeeRepo
        .findById(id)
        .filter(
            emp -> {
              if (Boolean.TRUE.equals(oyoFilter)) return Boolean.TRUE.equals(emp.getIsOyo());
              if (Boolean.FALSE.equals(oyoFilter)) return !Boolean.TRUE.equals(emp.getIsOyo());
              return true;
            });
  }

  public Optional<Variable> getVariable(Long id) {
    return variableRepo.findById(id);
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
          HttpStatus.BAD_REQUEST, "Bulk assigning auditors is not supported. Please assign auditors to audits individually.");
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
        employeeIds != null
            ? employeeIds.stream().filter(Objects::nonNull).distinct().toList()
            : List.of();

    List<Long> distinctFreelancerIds =
        freelancerIds != null
            ? freelancerIds.stream().filter(Objects::nonNull).distinct().toList()
            : List.of();

    List<Long> distinctVendorIds =
        vendorIds != null
            ? vendorIds.stream().filter(Objects::nonNull).distinct().toList()
            : List.of();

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

    if (distinctEmployeeIds.isEmpty()
        && distinctFreelancerIds.isEmpty()
        && distinctVendorIds.isEmpty()) {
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
        List<ProjectManager> pms = projectMgrRepo.findByIdIn(missingIds);
        for (ProjectManager pm : pms) {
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
          new ArrayList<>(
              distinctVariableIds.isEmpty() ? List.of() : variableRepo.findByIdIn(distinctVariableIds));
      if (resolvedVariables.size() < distinctVariableIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these variables do not exist.");
      }

      Set<Long> vendorIdSet = new HashSet<>(distinctVendorIds);
      if (!resolvedVariables.stream()
          .allMatch((vari) -> vari.getVendor() != null && vendorIdSet.contains(vari.getVendor().getId()))) {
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

      // 1. Check pairwise collision between target audits if multiple target audits are being assigned
      for (int i = 0; i < targetAudits.size(); i++) {
        Audit a1 = targetAudits.get(i);
        TimeWindow w1 = targetWindows.get(a1.getId());
        for (int j = i + 1; j < targetAudits.size(); j++) {
          Audit a2 = targetAudits.get(j);
          TimeWindow w2 = targetWindows.get(a2.getId());
          if (w1.overlaps(w2)) {
            String auditorName =
                !employees.isEmpty()
                    ? employees.get(0).getName()
                    : !freelancers.isEmpty()
                        ? freelancers.get(0).getName()
                        : !variables.isEmpty() ? variables.get(0).getName() : "Auditor";
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Auditor '" + auditorName + "' already has an audit assigned between "
                    + timeFrom + " and " + timeTo + " on " + w1.date + ".");
          }
        }
      }

      // 2. Check collision with existing active audits for each auditor
      Set<Long> targetAuditIdSet = new HashSet<>(distinctAuditIds);

      // (a) Employees
      if (!employees.isEmpty()) {
        List<AssignedEmployee> existingEmps = assignedEmpRepo.findByAuditCompletedIsNull();
        for (InternalAuditor emp : employees) {
          for (AssignedEmployee ae : existingEmps) {
            if (ae.getEmployee() == null || !ae.getEmployee().getId().equals(emp.getId())) continue;
            Audit existingAudit = ae.getAudit();
            if (existingAudit == null) continue;
            if (existingAudit.getCompleted() != null || existingAudit.getCancelled() != null) continue;
            if (targetAuditIdSet.contains(existingAudit.getId())) continue;
            if (existingAudit.getScheduledDate() == null) continue;
            if (existingAudit.getTimeFrom() == null || existingAudit.getTimeTo() == null) continue;

            TimeWindow existingWindow = toTimeWindow(existingAudit);
            for (TimeWindow targetWindow : targetWindows.values()) {
              if (targetWindow.overlaps(existingWindow)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Auditor '" + emp.getName() + "' already has an audit assigned between "
                        + existingAudit.getTimeFrom() + " and " + existingAudit.getTimeTo()
                        + " on " + existingAudit.getScheduledDate() + ".");
              }
            }
          }
        }
      }

      // (b) Freelancers
      if (!freelancers.isEmpty()) {
        List<AssignedFreelancer> existingFls = assignedFreelancerRepo.findByAuditCompletedIsNull();
        for (Freelancer fl : freelancers) {
          for (AssignedFreelancer af : existingFls) {
            if (af.getFreelancer() == null || !af.getFreelancer().getId().equals(fl.getId())) continue;
            Audit existingAudit = af.getAudit();
            if (existingAudit == null) continue;
            if (existingAudit.getCompleted() != null || existingAudit.getCancelled() != null) continue;
            if (targetAuditIdSet.contains(existingAudit.getId())) continue;
            if (existingAudit.getScheduledDate() == null) continue;
            if (existingAudit.getTimeFrom() == null || existingAudit.getTimeTo() == null) continue;

            TimeWindow existingWindow = toTimeWindow(existingAudit);
            for (TimeWindow targetWindow : targetWindows.values()) {
              if (targetWindow.overlaps(existingWindow)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Auditor '" + fl.getName() + "' already has an audit assigned between "
                        + existingAudit.getTimeFrom() + " and " + existingAudit.getTimeTo()
                        + " on " + existingAudit.getScheduledDate() + ".");
              }
            }
          }
        }
      }

      // (c) Variables
      if (!variables.isEmpty()) {
        List<AssignedVariable> existingVars = assignedVarRepo.findByAuditCompletedIsNull();
        for (Variable v : variables) {
          for (AssignedVariable av : existingVars) {
            if (av.getVariable() == null || !av.getVariable().getId().equals(v.getId())) continue;
            Audit existingAudit = av.getAudit();
            if (existingAudit == null) continue;
            if (existingAudit.getCompleted() != null || existingAudit.getCancelled() != null) continue;
            if (targetAuditIdSet.contains(existingAudit.getId())) continue;
            if (existingAudit.getScheduledDate() == null) continue;
            if (existingAudit.getTimeFrom() == null || existingAudit.getTimeTo() == null) continue;

            TimeWindow existingWindow = toTimeWindow(existingAudit);
            for (TimeWindow targetWindow : targetWindows.values()) {
              if (targetWindow.overlaps(existingWindow)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Auditor '" + v.getName() + "' already has an audit assigned between "
                        + existingAudit.getTimeFrom() + " and " + existingAudit.getTimeTo()
                        + " on " + existingAudit.getScheduledDate() + ".");
              }
            }
          }
        }
      }
    }

    List<Audit> savedAudits = new ArrayList<>();
    for (Audit audit : targetAudits) {
      // Clean up previous assignments for reassignment support
      assignedEmpRepo.deleteByAudit(audit);
      assignedFreelancerRepo.deleteByAudit(audit);
      assignedVarRepo.deleteByAudit(audit);
      assignedVendorRepo.deleteByAudit(audit);
      assignedEmpRepo.flush();
      assignedFreelancerRepo.flush();
      assignedVarRepo.flush();
      assignedVendorRepo.flush();

      if (!employees.isEmpty()) {
        List<AssignedEmployee> assignedEmps = new ArrayList<>();
        for (InternalAuditor employee : employees) {
          AssignedEmployee assignedEmployee = new AssignedEmployee();
          assignedEmployee.setAudit(audit);
          assignedEmployee.setEmployee(employee);
          assignedEmps.add(assignedEmployee);
        }
        assignedEmpRepo.saveAll(assignedEmps);
      }

      if (!freelancers.isEmpty()) {
        List<AssignedFreelancer> assignedFreelancers = new ArrayList<>();
        for (Freelancer freelancer : freelancers) {
          AssignedFreelancer assignedFreelancer = new AssignedFreelancer();
          assignedFreelancer.setAudit(audit);
          assignedFreelancer.setFreelancer(freelancer);
          assignedFreelancers.add(assignedFreelancer);
        }
        assignedFreelancerRepo.saveAll(assignedFreelancers);
      }

      audit.setVendor(!vendors.isEmpty() ? vendors.get(0) : null);

      if (!vendors.isEmpty()) {
        List<AssignedVendor> assignedVendors = new ArrayList<>();
        for (Vendor v : vendors) {
          AssignedVendor assignedVendor = new AssignedVendor();
          assignedVendor.setAudit(audit);
          assignedVendor.setVendor(v);
          assignedVendors.add(assignedVendor);
        }
        assignedVendorRepo.saveAll(assignedVendors);
      }

      if (!variables.isEmpty()) {
        List<AssignedVariable> assignedVars = new ArrayList<>();
        for (Variable variable : variables) {
          AssignedVariable assignedVariable = new AssignedVariable();
          assignedVariable.setAudit(audit);
          assignedVariable.setVariable(variable);
          assignedVars.add(assignedVariable);
        }
        assignedVarRepo.saveAll(assignedVars);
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

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> assignAuditorsBulk(
      List<Long> auditIds, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    return assignAuditorsBulk(
        auditIds,
        employeeIds,
        vendorId != null ? List.of(vendorId) : List.of(),
        variableIds,
        List.of(),
        null,
        null);
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit assignAuditors(
      Long id, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    List<Audit> audits = assignAuditorsBulk(List.of(id), employeeIds, vendorId, variableIds);
    return audits.get(0);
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

  private void sendAuditAssignmentNotificationsBulk(
      List<Audit> audits,
      List<InternalAuditor> employees,
      List<Variable> variables,
      List<Freelancer> freelancers) {
    if (notificationService == null || audits == null || audits.isEmpty()) {
      return;
    }

    int auditCount = audits.size();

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

    String title;
    String message;
    String link = "/auditor/upcoming";

    if (auditCount == 1) {
      Audit audit = audits.get(0);
      String storeInfo = "an upcoming audit";
      if (audit.getStore() != null) {
        String storeName = audit.getStore().getName();
        String clientName =
            audit.getStore().getBrand() != null && audit.getStore().getBrand().getClient() != null
                ? audit.getStore().getBrand().getClient().getName()
                : null;
        if (storeName != null && clientName != null) {
          storeInfo = storeName + " (" + clientName + ")";
        } else if (storeName != null) {
          storeInfo = storeName;
        }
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
            email,
            "ROLE_AUDITOR",
            title,
            message,
            "AUDIT",
            link);
        log.info(
            "Sent assignment notification (count={}) to auditor email: {}",
            auditCount,
            email);
      } catch (Exception e) {
        log.error(
            "Failed to create audit assignment notification for {}: {}",
            email,
            e.getMessage());
      }
    }
  }

  public Optional<Audit> getOne(long id) {
    return repo.findById(id);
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
    assignedVarRepo.deleteByAudit(audit);
    assignedVendorRepo.deleteByAudit(audit);
    assignedEmpRepo.flush();
    assignedFreelancerRepo.flush();
    assignedVarRepo.flush();
    assignedVendorRepo.flush();
    audit.setVendor(null);
    audit.setAssignedAt(null);
    Audit saved = repo.save(audit);
    return saved;
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit setScheduledDate(Long id, LocalDate scheduledDate) {
    return setScheduledDate(id, scheduledDate, null);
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
    if (isReschedule) {
      if (reason == null || reason.trim().isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Reason for rescheduling is required.");
      }
    }

    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedVariable> vars = assignedVarRepo.findByAuditIn(List.of(audit));
    List<AssignedFreelancer> freelancers =
        assignedFreelancerRepo.findByAuditIn(List.of(audit));

    audit.setScheduledDate(scheduledDate);
    audit.setScheduledAt(LocalDateTime.now());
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

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> rescheduleAuditsBulk(List<Long> auditIds, LocalDate scheduledDate) {
    return rescheduleAuditsBulk(auditIds, scheduledDate, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> rescheduleAuditsBulk(
      List<Long> auditIds, LocalDate scheduledDate, String reason) {
    if (auditIds == null || auditIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to reschedule.");
    }
    if (scheduledDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide a scheduled date.");
    }
    if (!scheduledDate.isAfter(LocalDate.now())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Scheduled date must be after the current date.");
    }
    List<Long> distinctIds = auditIds.stream().filter(Objects::nonNull).distinct().toList();
    if (distinctIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to reschedule.");
    }
    if (distinctIds.size() > 1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Bulk setting audit date is not supported. Please set audit dates individually.");
    }
    List<Audit> audits = repo.findAllById(distinctIds);
    if (audits.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "No matching audits found.");
    }

    boolean anyRescheduled =
        audits.stream()
            .anyMatch(
                a -> a.getScheduledDate() != null && !a.getScheduledDate().equals(scheduledDate));
    if (anyRescheduled && (reason == null || reason.trim().isEmpty())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Reason for rescheduling is required.");
    }

    for (Audit audit : audits) {
      if (audit.getCancelled() != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot reschedule a cancelled audit (ID: " + audit.getId() + ").");
      }
      if (audit.getCompleted() != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot reschedule a completed audit (ID: " + audit.getId() + ").");
      }
    }

    List<AssignedEmployee> allEmps = assignedEmpRepo.findByAuditIn(audits);
    List<AssignedVariable> allVars = assignedVarRepo.findByAuditIn(audits);
    List<AssignedFreelancer> allFreelancers = assignedFreelancerRepo.findByAuditIn(audits);

    List<AuditRescheduling> reschedulingsToSave = new ArrayList<>();
    LocalDateTime now = LocalDateTime.now();

    for (Audit audit : audits) {
      LocalDate prevDate = audit.getScheduledDate();
      audit.setScheduledDate(scheduledDate);
      audit.setScheduledAt(now);

      if (auditReschedulingRepo != null && prevDate != null && !prevDate.equals(scheduledDate)) {
        AuditRescheduling history = new AuditRescheduling();
        history.setAudit(audit);
        history.setPreviousDate(prevDate);
        history.setNewDate(scheduledDate);
        history.setReason(reason != null ? reason.trim() : "");
        history.setRescheduledAt(now);
        populateRescheduledBy(history);
        reschedulingsToSave.add(history);
      }
    }

    List<Audit> savedAudits = repo.saveAll(audits);
    if (!reschedulingsToSave.isEmpty() && auditReschedulingRepo != null) {
      auditReschedulingRepo.saveAll(reschedulingsToSave);
    }
    log.info("Rescheduled {} audit(s) to {}", savedAudits.size(), scheduledDate);

    if (!reschedulingsToSave.isEmpty()
        && (!allEmps.isEmpty() || !allVars.isEmpty() || !allFreelancers.isEmpty())) {
      sendAuditRescheduledNotificationsBulk(
          savedAudits, allEmps, allVars, allFreelancers, scheduledDate);
    }

    return savedAudits;
  }

  public Page<AuditRescheduling> getAuditReschedulings(
      org.springframework.data.jpa.domain.Specification<AuditRescheduling> spec,
      org.springframework.data.domain.Pageable pageable) {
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

  public java.util.Optional<AuditRescheduling> getAuditReschedulingById(Long id) {
    if (auditReschedulingRepo == null || id == null) {
      return java.util.Optional.empty();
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
      List<AssignedVariable> vars,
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
      for (AssignedVariable av : vars) {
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
        if (singleAudit.getStore() != null) {
          String storeName = singleAudit.getStore().getName();
          String clientName =
              singleAudit.getStore().getBrand() != null
                      && singleAudit.getStore().getBrand().getClient() != null
                  ? singleAudit.getStore().getBrand().getClient().getName()
                  : null;
          if (storeName != null && clientName != null) {
            storeInfo += " at " + storeName + " (" + clientName + ")";
          } else if (storeName != null) {
            storeInfo += " at " + storeName;
          }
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

  public Long getNext7DaysCount() {
    return getNext7DaysCount(null);
  }

  public Long getNext7DaysCount(Long pmId) {
    Specification<Audit> spec = AuditSpecifications.isAllocatedNext7Days();
    if (SecurityUtils.isCurrentUserBusinessHead() && pmId != null) {
      spec = spec.and(AuditSpecifications.forProjectManagerId(pmId));
    }
    return repo.count(spec);
  }

  public Long getWeekCount() {
    return getNext7DaysCount();
  }

  public Long getScheduledCount() {
    return getScheduledCount(null, null);
  }

  public Long getScheduledCount(Long pmId) {
    return getScheduledCount(pmId, null);
  }

  public Long getScheduledCount(Long pmId, Boolean isOyo) {
    Specification<Audit> spec = AuditSpecifications.isUnassigned();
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
    return repo.count(spec);
  }

  public Long getMissedCount() {
    return repo.count(AuditSpecifications.isScheduledMissed());
  }

  public Long getScheduledWithin2Days() {
    return getScheduledWithin2Days(null, null);
  }

  public Long getScheduledWithin2Days(Long pmId) {
    return getScheduledWithin2Days(pmId, null);
  }

  public Long getScheduledWithin2Days(Long pmId, Boolean isOyo) {
    Specification<Audit> spec =
        AuditSpecifications.isScheduledFuture().and(AuditSpecifications.isScheduledWithin2Days());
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

  public Long getRescheduledAuditsCount() {
    return getRescheduledAuditsCount(null, null, null);
  }

  public Long getRescheduledAuditsCount(Long pmId) {
    return getRescheduledAuditsCount(pmId, null, null);
  }

  public Long getRescheduledAuditsCount(Long pmId, DateRange dateRange) {
    return getRescheduledAuditsCount(pmId, dateRange, null);
  }

  public Long getRescheduledAuditsCount(Long pmId, DateRange dateRange, Boolean isOyo) {
    Specification<Audit> spec =
        AuditSpecifications.isRescheduled().and(AuditSpecifications.isPendingCompletion());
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

  // --- Allocated / Assigned Audits Queries ---

  private Specification<Audit> applyAllocatedStatusFilter(
      Specification<Audit> spec, String status) {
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

  public AuditSummaryResponse getAllocatedAggregates(AllocatedFilters filters) {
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

    Specification<Audit> baseSpec = spec;
    if (filters != null) {
      spec = applyAllocatedStatusFilter(spec, filters.status());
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

  public Page<ClientListItem> getAllocatedClientLi(String clientQry, Pageable pageable) {
    LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);
    return repo.getAllocatedClientLi(
        clientQry != null ? clientQry : "",
        tenMinutesAgo,
        auditService.getCurrentPmEmailOrNull(),
        pageable);
  }

  public Page<AuditWithAuditors> getAllocated(AllocatedFilters filters, Pageable pageable) {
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
      spec = applyAllocatedStatusFilter(spec, filters.status());
    }
    return getAuditWithAuditorsPage(spec, pageable);
  }

  public Page<AuditWithAuditors> getAllocatedForClient(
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
      spec = applyAllocatedStatusFilter(spec, filters.status());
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
