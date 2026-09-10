package com.adjectus.silver.controller;

import com.adjectus.silver.dto.request.EmployeeRequest;
import com.adjectus.silver.dto.response.EmployeeWorkload;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.service.EmployeeService;
import com.adjectus.silver.util.RaQueryParser;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EmployeeController {
  private final EmployeeService svc;

  public EmployeeController(EmployeeService employeeService) {
    this.svc = employeeService;
  }

  @GetMapping("/api/employees")
  public ResponseEntity<List<Employee>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Employee> page = svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "employees "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/employees/{id}")
  public ResponseEntity<Employee> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map((employee) -> ResponseEntity.ok().body(employee))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/employees")
  public ResponseEntity<Employee> create(@RequestBody EmployeeRequest reqBody)
      throws URISyntaxException {
    Employee createdEmployee = svc.create(new Employee(null, reqBody.name(), reqBody.phoneNum()));
    return ResponseEntity.created(new URI("/api/employees/" + createdEmployee.getId()))
        .body(createdEmployee);
  }

  @PutMapping("/api/employees/{id}")
  public ResponseEntity<Employee> update(
      @PathVariable long id, @RequestBody EmployeeRequest reqBody) throws URISyntaxException {
    Optional<Employee> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Employee updatedAuditor = svc.update(new Employee(id, reqBody.name(), reqBody.phoneNum()));
    return ResponseEntity.ok().body(updatedAuditor);
  }

  @DeleteMapping("/api/employees/{id}")
  public ResponseEntity<Employee> delete(@PathVariable long id) {
    Optional<Employee> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }

  @GetMapping("/api/employees/workload")
  public ResponseEntity<List<EmployeeWorkload>> getEmployeeWorkload() {
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "employeeWorkloads 0-20/20");

    return ResponseEntity.ok().headers(headers).body(svc.getEmployeeWorkload());
  }
}
