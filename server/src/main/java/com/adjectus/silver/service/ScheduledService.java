package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.ScheduledFilters;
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
import java.util.ArrayList;
import java.util.List;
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

  public ScheduledService(
      AuditRepository auditRepository,
      EmployeeRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      AssignedVarRepository assignedVarRepository) {
    this.repo = auditRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public Page<ClientListItem> getClientLi(Pageable pageable) {
    return repo.getScheduledClientLi(pageable);
  }

  public Page<Audit> getAll(ScheduledFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        Specification.where(AuditSpecifications.isScheduled())
            .and(AuditSpecifications.hasCityId(filters.cityId()))
            .and(AuditSpecifications.hasClientId(filters.clientId()))
            .and(AuditSpecifications.hasStoreNameLike(filters.q()))
            .and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledDateRange()));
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
    if (audit.getScheduledDate() == null) {
      throw new ScheduledException("Audit does not have a scheduled date.");
    }

    if ((employeeIds == null || employeeIds.isEmpty()) && vendorId == null) {
      throw new ScheduledException(
          "Either internal employees or a vendor must be assigned for auditing.");
    }

    if (employeeIds != null && !employeeIds.isEmpty()) {
      List<Employee> employees = employeeRepo.findByIdIn(employeeIds);
      if (employees.size() < employeeIds.size()) {
        throw new ScheduledException("Some of these employees do not exist");
      }

      List<AssignedEmployee> assignedEmps = new ArrayList<>();
      for (int i = 0; i < employees.size(); i++) {
        AssignedEmployee assignedEmployee = new AssignedEmployee();
        assignedEmployee.setAudit(audit);
        assignedEmployee.setEmployee(employees.get(i));
        assignedEmps.add(assignedEmployee);
      }
      assignedEmpRepo.saveAll(assignedEmps);
    }

    if (vendorId != null) {
      Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
      if (optVendor.isEmpty()) {
        throw new ScheduledException("Vendor not found");
      }
      Vendor vendor = optVendor.get();

      if (variableIds.isEmpty()) {
        throw new ScheduledException("Please select a variable if choosing a vendor.");
      }

      List<Variable> variables = variableRepo.findByIdIn(variableIds);
      if (variables.size() < variableIds.size()) {
        throw new ScheduledException("Some of these variables do not exist.");
      }

      if (!variables.stream().allMatch((vari) -> vari.getVendor().getId().equals(vendor.getId()))) {
        throw new ScheduledException(
            "At least one of these variables does not belong to the vendor '"
                + vendor.getName()
                + "'.");
      }

      audit.setVendor(vendor);

      List<AssignedVariable> assignedVars = new ArrayList<>();
      for (int i = 0; i < variables.size(); i++) {
        AssignedVariable assignedVariable = new AssignedVariable();
        assignedVariable.setAudit(audit);
        assignedVariable.setVariable(variables.get(i));
        assignedVars.add(assignedVariable);
      }
      assignedVarRepo.saveAll(assignedVars);
    }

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
