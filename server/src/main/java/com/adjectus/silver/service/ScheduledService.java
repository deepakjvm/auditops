package com.adjectus.silver.service;

import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.adjectus.silver.dto.ScheduledClientLi;
import com.adjectus.silver.dto.ScheduledClientFilters;
import com.adjectus.silver.dto.ScheduledOverviewFilters;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.exception.AuditNotFoundException;
import com.adjectus.silver.exception.AuditBadRequestException;
import com.adjectus.silver.exception.EmployeeNotFoundException;
import com.adjectus.silver.exception.VariableBadRequestException;
import com.adjectus.silver.exception.EmployeeBadRequestException;
import com.adjectus.silver.exception.VendorNotFoundException;
import com.adjectus.silver.exception.VariableNotFoundException;
import com.adjectus.silver.exception.VendorBadRequestException;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import com.adjectus.silver.repository.VendorRepository;
import com.adjectus.silver.util.AuditSpecifications;
import com.adjectus.silver.repository.VariableRepository;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;

@Service
public class ScheduledService {
  private final AuditRepository repo;
  private final EmployeeRepository employeeRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final AssignedVarRepository assignedVarRepo;

  public ScheduledService(AuditRepository auditRepository, EmployeeRepository employeeRepository,
      AssignedEmpRepository assignedEmpRepository, VendorRepository vendorRepository,
      VariableRepository variableRepository, AssignedVarRepository assignedVarRepository) {
    this.repo = auditRepository;
    this.employeeRepo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public Page<Audit> getAll(ScheduledOverviewFilters filters, Pageable pageable) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isScheduled())
        .and(AuditSpecifications.hasNoAssignedEmployees())
        .and(AuditSpecifications.hasNoAssignedVendor()
        .and(AuditSpecifications.hasCityId(filters.cityId()))
        .and(AuditSpecifications.hasClientId(filters.clientId())));
    return repo.findAll(spec, pageable);
  }

  public Page<ScheduledClientLi> getScheduledClientsLi(Pageable pageable) {
    return repo.getScheduledClientsLi(pageable);
  }

  public Page<Audit> findScheduledForClient(ScheduledClientFilters filters, Pageable pageable) {
    Specification<Audit> spec = Specification.where(AuditSpecifications.isScheduled())
        .and(AuditSpecifications.hasNoAssignedEmployees())
        .and(AuditSpecifications.hasNoAssignedVendor()
            .and(AuditSpecifications.hasCityId(filters.cityId()))
            .and(AuditSpecifications.hasClientId(filters.clientId()))
            .and(AuditSpecifications.hasStoreNameLike(filters.q())))
        .and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledDateRange()));
    return repo.findAll(spec, pageable);
  }

  public List<Employee> getFreeEmployees() {
    List<Employee> alreadyAssigned = assignedEmpRepo.findAllByAuditCompletedIsNull().stream()
        .map((assiEmp) -> assiEmp.getEmployee())
        .toList();
    List<Employee> all = employeeRepo.findAll();

    Set<Long> alreadyAssignedIds = alreadyAssigned.stream()
        .map(Employee::getId)
        .collect(Collectors.toSet());

    List<Employee> free = all.stream().filter((emp) -> !alreadyAssignedIds.contains(emp.getId())).toList();

    return free;
  }

  public List<Variable> getFreeVariables(Long vendorId) {
    Optional<Vendor> optVendor = vendorRepo.findById(vendorId);
    if (optVendor.isEmpty()) {
      throw new VendorNotFoundException("Vendor not found.");
    }

    List<Variable> vendorVariables = variableRepo.findAllByVendorId(vendorId);
    List<Variable> busyVariables = assignedVarRepo.findAllByVariableInAndAuditCompletedIsNull(vendorVariables)
        .stream().map((assiVar) -> assiVar.getVariable()).toList();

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
  public Audit assignAuditors(Long auditId, List<Long> employeeIds, Long vendorId, List<Long> variableIds) {
    Optional<Audit> optAudit = repo.findById(auditId);
    if (optAudit.isEmpty()) {
      throw new AuditNotFoundException("Audit not found");
    }

    Audit audit = optAudit.get();
    if (audit.getScheduledDate() == null) {
      throw new AuditBadRequestException("Audits without a scheduled date cannot be assigned auditors.");
    }

    if ((employeeIds == null || employeeIds.isEmpty()) && vendorId == null) {
      throw new AuditBadRequestException("Either internal employees or a vendor must be assigned for auditing.");
    }

    if (employeeIds != null && !employeeIds.isEmpty()) {
      List<Employee> employees = employeeRepo.findAllByIdIn(employeeIds);
      if (employees.size() < employeeIds.size()) {
        throw new EmployeeNotFoundException("Some of these employees do not exist");
      }
      Set<Long> freeEmployeeIds = new HashSet<>(getFreeEmployees().stream().map((fe) -> fe.getId()).toList());
      if (!employees.stream().map((emp) -> emp.getId()).allMatch((emp) -> freeEmployeeIds.contains(emp))) {
        throw new EmployeeBadRequestException("At least one employee found that is already engaged in an audit.");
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
        throw new VendorNotFoundException("Vendor not found");
      }
      Vendor vendor = optVendor.get();

      if (variableIds.isEmpty()) {
        throw new VendorBadRequestException("Please select a variable if choosing a vendor.");
      }

      List<Variable> variables = variableRepo.findAllByIdIn(variableIds);
      if (variables.size() < variableIds.size()) {
        throw new VariableNotFoundException("Some of these variables do not exist.");
      }

      if (!variables.stream().allMatch((vari) -> vari.getVendor().getId().equals(vendor.getId()))) {
        throw new VariableBadRequestException(
            "At least one of these variables does not belong to the vendor '" + vendor.getName() + "'.");
      }
      List<Variable> freeVariables = getFreeVariables(vendor.getId());

      for (int i = 0; i < variables.size(); i++) {
        boolean isFree = false;
        for (int j = 0; j < freeVariables.size(); j++) {
          if (variables.get(i).getId().equals(freeVariables.get(j).getId())) {
            isFree = true;
            break;
          }
        }
        if (!isFree) {
          throw new VariableBadRequestException("At least one of the variables given is already engaged in an audit.");
        }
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
}
