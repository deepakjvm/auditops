package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.DateRange;
import com.adjectus.silver.dto.response.EmployeeWorkload;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class EmployeeService {
  private final EmployeeRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;

  public EmployeeService(
      EmployeeRepository employeeRepository, AssignedEmpRepository assignedEmpRepository) {
    this.repo = employeeRepository;
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public Page<Employee> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<Employee> getAllWithFilter(String q, Pageable pageable) {
    if (q == null || q.isBlank()) {
      return repo.findAll(pageable);
    }
    String search = q.trim();
    return repo.findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCase(
        search, search, pageable);
  }

  public Optional<Employee> getOne(long id) {
    return repo.findById(id);
  }

  public List<Employee> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Employee create(Employee employee) {
    return repo.save(employee);
  }

  public Employee update(Employee employee) {
    return repo.save(employee);
  }

  public void delete(Employee employee) {
    repo.delete(employee);
  }

  public List<EmployeeWorkload> getEmployeeWorkload(Sort sort, DateRange dateRange) {
    Pageable pageable = Pageable.unpaged();
    List<EmployeeWorkload> workloads =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? assignedEmpRepo.getEmployeeWorkload(dateRange.from(), dateRange.to(), pageable)
                : assignedEmpRepo.getEmployeeWorkload(pageable));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<EmployeeWorkload> comp =
            switch (prop) {
              case "name" ->
                  Comparator.comparing(
                      e -> e.name() != null ? e.name() : "", String.CASE_INSENSITIVE_ORDER);
              case "today" -> Comparator.comparing(e -> e.today() != null ? e.today() : 0L);
              case "assigned" ->
                  Comparator.comparing(e -> e.assigned() != null ? e.assigned() : 0L);
              case "completed" ->
                  Comparator.comparing(e -> e.completed() != null ? e.completed() : 0L);
              case "total" -> Comparator.comparing(e -> e.total() != null ? e.total() : 0L);
              case "id" -> Comparator.comparing(e -> e.id() != null ? e.id() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          workloads.sort(comp);
          break;
        }
      }
    }
    return workloads;
  }

  public List<EmployeeWorkload> getEmployeeWorkload(Sort sort) {
    return getEmployeeWorkload(sort, null);
  }

  public List<EmployeeWorkload> getEmployeeWorkload() {
    return getEmployeeWorkload(null, null);
  }
}
