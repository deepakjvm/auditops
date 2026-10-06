package com.adjectus.silver.audit;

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
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.silver.audit.dto.AuditSummaryResponse;
import com.adjectus.silver.audit.dto.ScheduledFilters;
import com.adjectus.silver.client.dto.ClientListItem;
import com.adjectus.silver.employee.Employee;
import com.adjectus.silver.employee.EmployeeRepository;
import com.adjectus.silver.notification.NotificationService;
import com.adjectus.silver.vendor.Variable;
import com.adjectus.silver.vendor.VariableRepository;
import com.adjectus.silver.vendor.Vendor;
import com.adjectus.silver.vendor.VendorRepository;
import com.adjectus.silver.vendor.dto.AvailableVendorDto;

@Slf4j
@Service
public class ScheduledService {
  private final AuditRepository repo;
  private final EmployeeRepository employeeRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final AuditService auditService;
  private final NotificationService notificationService;

  public ScheduledService(
      AuditRepository auditRepository,
      EmployeeRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      AssignedVarRepository assignedVarRepository,
      AuditService auditService,
      NotificationService notificationService) {
    this.repo = auditRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.assignedVarRepo = assignedVarRepository;
    this.auditService = auditService;
    this.notificationService = notificationService;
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
    }
    long auditsCount = repo.count(spec);
    long clientsCount = auditService.countDistinctClients(spec);
    return new AuditSummaryResponse(clientsCount, auditsCount);
  }

  public Page<ClientListItem> getClientLi(String clientQry, Pageable pageable) {
    LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);
    return repo.getScheduledClientLi(clientQry != null ? clientQry : "", tenMinutesAgo, pageable);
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
    return repo.findAll(spec, pageable);
  }

  public List<Employee> getFreeEmployees() {
    return getFreeEmployees(null, null);
  }

  public List<Employee> getFreeEmployees(List<Long> targetAuditIds, LocalDate targetDate) {
    LocalDate earliestDate = targetDate;
    if (targetAuditIds != null && !targetAuditIds.isEmpty()) {
      List<Audit> targetAudits = repo.findAllById(targetAuditIds);
      LocalDate minDate =
          targetAudits.stream()
              .map(Audit::getScheduledDate)
              .filter(Objects::nonNull)
              .min(LocalDate::compareTo)
              .orElse(null);
      if (earliestDate == null || (minDate != null && minDate.isBefore(earliestDate))) {
        earliestDate = minDate;
      }
    }

    LocalDate thresholdDate = earliestDate != null ? earliestDate.minusDays(4) : null;
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditCompletedIsNull();
    Set<Long> busyEmployeeIds = new HashSet<>();

    for (AssignedEmployee ae : assignedEmps) {
      Audit audit = ae.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (thresholdDate != null
          && audit.getScheduledDate() != null
          && !audit.getScheduledDate().isAfter(thresholdDate)) {
        continue;
      }

      if (ae.getEmployee() != null) {
        busyEmployeeIds.add(ae.getEmployee().getId());
      }
    }

    List<Employee> all = employeeRepo.findAll();
    return all.stream().filter(emp -> !busyEmployeeIds.contains(emp.getId())).toList();
  }

  public List<Variable> getFreeVariables(Long vendorId) {
    return getFreeVariables(vendorId, null, null);
  }

  public List<Variable> getFreeVariables(
      Long vendorId, List<Long> targetAuditIds, LocalDate targetDate) {
    Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
    if (optVendor.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor with given id not found.");
    }

    LocalDate earliestDate = targetDate;
    if (targetAuditIds != null && !targetAuditIds.isEmpty()) {
      List<Audit> targetAudits = repo.findAllById(targetAuditIds);
      LocalDate minDate =
          targetAudits.stream()
              .map(Audit::getScheduledDate)
              .filter(Objects::nonNull)
              .min(LocalDate::compareTo)
              .orElse(null);
      if (earliestDate == null || (minDate != null && minDate.isBefore(earliestDate))) {
        earliestDate = minDate;
      }
    }

    LocalDate thresholdDate = earliestDate != null ? earliestDate.minusDays(4) : null;
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<Variable> vendorVariables = variableRepo.findByVendorId(vendorId);
    List<AssignedVariable> assignedVars =
        assignedVarRepo.findByVariableInAndAuditCompletedIsNull(vendorVariables);

    Set<Long> busyVariableIds = new HashSet<>();
    for (AssignedVariable av : assignedVars) {
      Audit audit = av.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (thresholdDate != null
          && audit.getScheduledDate() != null
          && !audit.getScheduledDate().isAfter(thresholdDate)) {
        continue;
      }

      if (av.getVariable() != null) {
        busyVariableIds.add(av.getVariable().getId());
      }
    }

    return vendorVariables.stream().filter(v -> !busyVariableIds.contains(v.getId())).toList();
  }

  public List<AvailableVendorDto> getAvailableVendors() {
    return getAvailableVendors(null, null);
  }

  public List<AvailableVendorDto> getAvailableVendors(
      List<Long> targetAuditIds, LocalDate targetDate) {
    LocalDate earliestDate = targetDate;
    if (targetAuditIds != null && !targetAuditIds.isEmpty()) {
      List<Audit> targetAudits = repo.findAllById(targetAuditIds);
      LocalDate minDate =
          targetAudits.stream()
              .map(Audit::getScheduledDate)
              .filter(Objects::nonNull)
              .min(LocalDate::compareTo)
              .orElse(null);
      if (earliestDate == null || (minDate != null && minDate.isBefore(earliestDate))) {
        earliestDate = minDate;
      }
    }

    LocalDate thresholdDate = earliestDate != null ? earliestDate.minusDays(4) : null;
    Set<Long> targetAuditIdSet = targetAuditIds != null ? new HashSet<>(targetAuditIds) : Set.of();

    List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditCompletedIsNull();
    Set<Long> busyVariableIds = new HashSet<>();

    for (AssignedVariable av : assignedVars) {
      Audit audit = av.getAudit();
      if (audit == null) continue;
      if (audit.getCompleted() != null) continue;
      if (audit.getCancelled() != null) continue;
      if (targetAuditIdSet.contains(audit.getId())) continue;

      if (thresholdDate != null
          && audit.getScheduledDate() != null
          && !audit.getScheduledDate().isAfter(thresholdDate)) {
        continue;
      }

      if (av.getVariable() != null) {
        busyVariableIds.add(av.getVariable().getId());
      }
    }

    List<Vendor> allVendors = vendorRepo.findAll(Sort.by("name").ascending());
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

  public List<Employee> getEmployeesByIds(List<Long> ids) {
    return employeeRepo.findByIdIn(ids);
  }

  public List<Variable> getVariablesByIds(List<Long> ids) {
    return variableRepo.findByIdIn(ids);
  }

  public Optional<Employee> getEmployee(Long id) {
    return employeeRepo.findById(id);
  }

  public Optional<Variable> getVariable(Long id) {
    return variableRepo.findById(id);
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> assignAuditorsBulk(
      List<Long> auditIds, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    if (auditIds == null || auditIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to assign.");
    }

    List<Long> distinctAuditIds = auditIds.stream().filter(Objects::nonNull).distinct().toList();
    if (distinctAuditIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please provide at least one audit to assign.");
    }

    List<Long> distinctEmployeeIds =
        employeeIds != null
            ? employeeIds.stream().filter(Objects::nonNull).distinct().toList()
            : List.of();

    List<Long> distinctVariableIds =
        variableIds != null
            ? variableIds.stream().filter(Objects::nonNull).distinct().toList()
            : List.of();

    if (vendorId == null && !distinctVariableIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please select a vendor if assigning variables.");
    }

    if (vendorId != null && distinctVariableIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Please select a variable if choosing a vendor.");
    }

    if (distinctEmployeeIds.isEmpty() && vendorId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Either internal employees or a vendor must be assigned for auditing.");
    }

    List<Employee> employees = List.of();
    if (!distinctEmployeeIds.isEmpty()) {
      employees = employeeRepo.findByIdIn(distinctEmployeeIds);
      if (employees.size() < distinctEmployeeIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these employees do not exist");
      }
    }

    Vendor vendor = null;
    List<Variable> variables = List.of();
    if (vendorId != null) {
      Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
      if (optVendor.isEmpty()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor not found");
      }
      vendor = optVendor.get();

      variables = variableRepo.findByIdIn(distinctVariableIds);
      if (variables.size() < distinctVariableIds.size()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Some of these variables do not exist.");
      }

      final Long vId = vendor.getId();
      final String vName = vendor.getName();
      if (!variables.stream().allMatch((vari) -> vari.getVendor().getId().equals(vId))) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "At least one of these variables does not belong to the vendor '" + vName + "'.");
      }
    }

    List<Audit> savedAudits = new ArrayList<>();
    for (Long auditId : distinctAuditIds) {
      Optional<Audit> optAudit = repo.findById(auditId);
      if (optAudit.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit with given id not found: " + auditId);
      }
      Audit audit = optAudit.get();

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
      if (!audit.getScheduledDate().isAfter(LocalDate.now())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot assign auditors to an audit whose scheduled date has arrived or passed.");
      }

      // Clean up previous assignments for reassignment support
      assignedEmpRepo.deleteByAudit(audit);
      assignedVarRepo.deleteByAudit(audit);

      if (!employees.isEmpty()) {
        List<AssignedEmployee> assignedEmps = new ArrayList<>();
        for (Employee employee : employees) {
          AssignedEmployee assignedEmployee = new AssignedEmployee();
          assignedEmployee.setAudit(audit);
          assignedEmployee.setEmployee(employee);
          assignedEmps.add(assignedEmployee);
        }
        assignedEmpRepo.saveAll(assignedEmps);
      }

      audit.setVendor(vendor);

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

      audit.setAssignedAt(LocalDateTime.now());
      savedAudits.add(repo.save(audit));
    }

    log.info(
        "Assigned auditors to {} audit(s): {} employee(s) {}, vendorId={}, {} variable(s) {}",
        savedAudits.size(),
        employees.size(),
        distinctEmployeeIds,
        vendorId,
        variables.size(),
        distinctVariableIds);

    sendAuditAssignmentNotificationsBulk(savedAudits, employees, variables);

    return savedAudits;
  }

  @Transactional(rollbackFor = Exception.class)
  public Audit assignAuditors(
      Long id, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    List<Audit> audits = assignAuditorsBulk(List.of(id), employeeIds, vendorId, variableIds);
    return audits.get(0);
  }

  private void sendAuditAssignmentNotificationsBulk(
      List<Audit> audits, List<Employee> employees, List<Variable> variables) {
    if (notificationService == null || audits == null || audits.isEmpty()) {
      return;
    }

    int auditCount = audits.size();

    Set<String> recipientEmails = new HashSet<>();
    if (employees != null) {
      for (Employee emp : employees) {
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
  public Audit setScheduledDate(Long id, LocalDate scheduledDate) {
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
    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedVariable> vars = assignedVarRepo.findByAuditIn(List.of(audit));

    assignedEmpRepo.deleteByAudit(audit);
    assignedVarRepo.deleteByAudit(audit);
    audit.setVendor(null);
    audit.setAssignedAt(null);
    audit.setScheduledDate(scheduledDate);
    audit.setScheduledAt(LocalDateTime.now());
    Audit saved = repo.save(audit);
    log.info("Audit ID {} rescheduled to {} (previous date: {})", id, scheduledDate, prevDate);

    if (prevDate != null && !prevDate.equals(scheduledDate) && (!emps.isEmpty() || !vars.isEmpty())) {
      sendAuditRescheduledNotificationsBulk(List.of(saved), emps, vars, scheduledDate);
    }

    return saved;
  }

  @Transactional(rollbackFor = Exception.class)
  public List<Audit> rescheduleAuditsBulk(List<Long> auditIds, LocalDate scheduledDate) {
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
    List<Audit> audits = repo.findAllById(distinctIds);
    if (audits.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "No matching audits found.");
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

    for (Audit audit : audits) {
      assignedEmpRepo.deleteByAudit(audit);
      assignedVarRepo.deleteByAudit(audit);
      audit.setVendor(null);
      audit.setAssignedAt(null);
      audit.setScheduledDate(scheduledDate);
      audit.setScheduledAt(LocalDateTime.now());
    }

    List<Audit> savedAudits = repo.saveAll(audits);
    log.info("Rescheduled {} audit(s) to {}", savedAudits.size(), scheduledDate);

    if (!allEmps.isEmpty() || !allVars.isEmpty()) {
      sendAuditRescheduledNotificationsBulk(savedAudits, allEmps, allVars, scheduledDate);
    }

    return savedAudits;
  }

  private void sendAuditRescheduledNotificationsBulk(
      List<Audit> audits,
      List<AssignedEmployee> emps,
      List<AssignedVariable> vars,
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
    return repo.count(AuditSpecifications.isAllocatedNext7Days());
  }

  public Long getWeekCount() {
    return getNext7DaysCount();
  }

  public Long getScheduledCount() {
    return repo.count(AuditSpecifications.isScheduledFuture());
  }

  public Long getMissedCount() {
    return repo.count(AuditSpecifications.isScheduledMissed());
  }

  public Long getScheduledWithin2Days() {
    Specification<Audit> spec =
        AuditSpecifications.isScheduledFuture().and(AuditSpecifications.isScheduledWithin2Days());
    return repo.count(spec);
  }
}
