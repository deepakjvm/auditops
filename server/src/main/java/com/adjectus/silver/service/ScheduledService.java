package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.ScheduledFilters;
import com.adjectus.silver.dto.response.AuditSummaryResponse;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.exception.ScheduledException;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import com.adjectus.silver.repository.VariableRepository;
import com.adjectus.silver.repository.VendorRepository;
import com.adjectus.silver.util.AuditSpecifications;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduledService {
  private final AuditRepository repo;
  private final EmployeeRepository employeeRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final AuditService auditService;

  public ScheduledService(
      AuditRepository auditRepository,
      EmployeeRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      AssignedVarRepository assignedVarRepository,
      AuditService auditService) {
    this.repo = auditRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.assignedVarRepo = assignedVarRepository;
    this.auditService = auditService;
  }

  public AuditSummaryResponse getAggregates(ScheduledFilters filters) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isScheduled());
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
      if (filters.scheduledDateRange() != null) {
        spec = spec.and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledDateRange()));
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
    return repo.getScheduledClientLi(
        clientQry != null ? clientQry : "", tenMinutesAgo, pageable);
  }

  public Page<Audit> getAll(ScheduledFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isScheduled())
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(AuditSpecifications.hasClientId(filters != null ? filters.clientId() : null))
            .and(AuditSpecifications.hasBrandId(filters != null ? filters.brandId() : null))
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.scheduledDateRange() : null));
    return repo.findAll(spec, pageable);
  }

  public List<Employee> getFreeEmployees() {
    List<Employee> alreadyAssigned =
        assignedEmpRepo.findByAuditCompletedIsNull().stream()
            .map((assiEmp) -> assiEmp.getEmployee())
            .toList();
    List<Employee> all = employeeRepo.findAll();

    Set<Long> alreadyAssignedIds =
        alreadyAssigned.stream().map(Employee::getId).collect(Collectors.toSet());

    List<Employee> free =
        all.stream().filter((emp) -> !alreadyAssignedIds.contains(emp.getId())).toList();

    return free;
  }

  public List<Variable> getFreeVariables(Long vendorId) {
    Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
    if (optVendor.isEmpty()) {
      throw new ScheduledException("Vendor with given id not found.");
    }

    List<Variable> vendorVariables = variableRepo.findByVendorId(vendorId);
    List<Variable> busyVariables =
        assignedVarRepo.findByVariableInAndAuditCompletedIsNull(vendorVariables).stream()
            .map((assiVar) -> assiVar.getVariable())
            .toList();

    List<Variable> freeVariables = new ArrayList<>();
    for (int i = 0; i < vendorVariables.size(); i++) {
      Variable variable = vendorVariables.get(i);
      boolean isBusy = false;
      for (int j = 0; j < busyVariables.size(); j++) {
        if (variable.getId().equals(busyVariables.get(j).getId())) {
          isBusy = true;
        }
      }
      if (!isBusy) {
        freeVariables.add(variable);
      }
    }
    return freeVariables;
  }

  @Transactional
  public Audit assignAuditors(
      Long id, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    Optional<Audit> optAudit = repo.findById(id);
    if (optAudit.isEmpty()) {
      throw new ScheduledException("Audit with given id not found");
    }
    Audit audit = optAudit.get();

    if (audit.getCancelled() != null) {
      throw new ScheduledException("Cannot assign auditors to a cancelled audit.");
    }
    if (audit.getCompleted() != null) {
      throw new ScheduledException("Cannot assign auditors to a completed audit.");
    }

    if (audit.getScheduledDate() == null) {
      throw new ScheduledException("Audit does not have a scheduled date.");
    }
    if (!audit.getScheduledDate().isAfter(LocalDate.now())) {
      throw new ScheduledException(
          "Cannot assign auditors to an audit whose scheduled date has arrived or passed.");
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
      throw new ScheduledException("Please select a vendor if assigning variables.");
    }

    if (vendorId != null && distinctVariableIds.isEmpty()) {
      throw new ScheduledException("Please select a variable if choosing a vendor.");
    }

    if (distinctEmployeeIds.isEmpty() && vendorId == null) {
      throw new ScheduledException(
          "Either internal employees or a vendor must be assigned for auditing.");
    }

    List<Employee> employees = List.of();
    if (!distinctEmployeeIds.isEmpty()) {
      employees = employeeRepo.findByIdIn(distinctEmployeeIds);
      if (employees.size() < distinctEmployeeIds.size()) {
        throw new ScheduledException("Some of these employees do not exist");
      }
    }

    Vendor vendor = null;
    List<Variable> variables = List.of();
    if (vendorId != null) {
      Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
      if (optVendor.isEmpty()) {
        throw new ScheduledException("Vendor not found");
      }
      vendor = optVendor.get();

      variables = variableRepo.findByIdIn(distinctVariableIds);
      if (variables.size() < distinctVariableIds.size()) {
        throw new ScheduledException("Some of these variables do not exist.");
      }

      final Long vId = vendor.getId();
      final String vName = vendor.getName();
      if (!variables.stream().allMatch((vari) -> vari.getVendor().getId().equals(vId))) {
        throw new ScheduledException(
            "At least one of these variables does not belong to the vendor '"
                + vName
                + "'.");
      }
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
    return repo.save(audit);
  }

  public Optional<Audit> getOne(long id) {
    return repo.findById(id);
  }

  public Long getWeekCount() {
    return repo.count(AuditSpecifications.isScheduledThisWeek());
  }

  public Long getScheduledCount() {
    return repo.count(AuditSpecifications.isScheduled());
  }

  public Long getScheduledWithin2Days() {
    Specification<Audit> spec =
        AuditSpecifications.isScheduled().and(AuditSpecifications.isScheduledWithin2Days());
    return repo.count(spec);
  }
}
