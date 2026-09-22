package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.DateRange;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import com.adjectus.silver.entity.Address;
import com.adjectus.silver.repository.CityRepository;
import tools.jackson.databind.ObjectMapper;

@RestController
public class EmployeeController {
  private final EmployeeService svc;
  private final PasswordEncoder passwordEncoder;
  private final CityRepository cityRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public EmployeeController(
      EmployeeService employeeService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository) {
    this.svc = employeeService;
    this.passwordEncoder = passwordEncoder;
    this.cityRepo = cityRepository;
  }

  public EmployeeController(EmployeeService employeeService, PasswordEncoder passwordEncoder) {
    this(employeeService, passwordEncoder, null);
  }

  @GetMapping("/api/employees")
  public ResponseEntity<List<Employee>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids =
            mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("q")) {
        q = root.get("q").asText(null);
      } else if (root.has("name")) {
        q = root.get("name").asText(null);
      }
    }

    long[] rangeValues =
        (range != null && !range.isBlank())
            ? RaQueryParser.parseRange(range)
            : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("id").ascending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Employee> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, pageable)
            : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "employees " + start + "-" + end + "/" + page.getTotalElements());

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
    Employee employee = new Employee();
    employee.setName(reqBody.name());
    employee.setPhoneNum(reqBody.phoneNum());
    employee.setEmail(reqBody.email());
    employee.setDesignation(reqBody.designation());
    employee.setVehicle(reqBody.vehicle());
    employee.setRole("ROLE_AUDITOR");
    if (passwordEncoder != null) {
      employee.setPassword(passwordEncoder.encode("password"));
    }

    if (reqBody.address() != null) {
      Address address = new Address();
      address.setDetailedAddress(reqBody.address().detailedAddress());
      Long cityId = reqBody.address().resolveCityId();
      if (cityId != null && cityRepo != null) {
        cityRepo.findById(cityId).ifPresent(address::setCity);
      } else if (reqBody.address().resolveCityName() != null && cityRepo != null) {
        cityRepo.findByName(reqBody.address().resolveCityName()).ifPresent(address::setCity);
      }
      employee.setAddress(address);
    }

    Employee createdEmployee = svc.create(employee);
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

    Employee emp = optional.get();
    emp.setName(reqBody.name());
    emp.setPhoneNum(reqBody.phoneNum());
    if (reqBody.email() != null) {
      emp.setEmail(reqBody.email());
    }
    emp.setDesignation(reqBody.designation());
    emp.setVehicle(reqBody.vehicle());

    if (reqBody.address() != null) {
      Address address = emp.getAddress();
      if (address == null) {
        address = new Address();
      }
      address.setDetailedAddress(reqBody.address().detailedAddress());
      Long cityId = reqBody.address().resolveCityId();
      if (cityId != null && cityRepo != null) {
        address.setCity(cityRepo.findById(cityId).orElse(null));
      } else if (reqBody.address().resolveCityName() != null && cityRepo != null) {
        address.setCity(cityRepo.findByName(reqBody.address().resolveCityName()).orElse(null));
      } else if (cityId == null) {
        address.setCity(null);
      }
      emp.setAddress(address);
    }

    Employee updatedAuditor = svc.update(emp);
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

  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("dateRange")) {
        return mapper.treeToValue(node.get("dateRange"), DateRange.class);
      }
      if (node.has("scheduledDateRange")) {
        return mapper.treeToValue(node.get("scheduledDateRange"), DateRange.class);
      }
      if (node.has("createdDateRange")) {
        return mapper.treeToValue(node.get("createdDateRange"), DateRange.class);
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @GetMapping("/api/employees/workload")
  public ResponseEntity<List<EmployeeWorkload>> getEmployeeWorkload(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    List<EmployeeWorkload> list = svc.getEmployeeWorkload(sorting, dateRange);
    int total = list.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          list = list.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "employeeWorkloads " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(list);
  }
}
