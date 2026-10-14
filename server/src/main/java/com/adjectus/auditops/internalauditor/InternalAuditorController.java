package com.adjectus.auditops.internalauditor;

import jakarta.servlet.http.HttpServletRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorRequest;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload;

@RestController
public class InternalAuditorController {
  private final InternalAuditorService svc;
  private final PasswordEncoder passwordEncoder;
  private final CityRepository cityRepo;
  private final com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public InternalAuditorController(
      InternalAuditorService internalAuditorService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo) {
    this.svc = internalAuditorService;
    this.passwordEncoder = passwordEncoder;
    this.cityRepo = cityRepository;
    this.projectMgrRepo = projectMgrRepo;
  }

  public InternalAuditorController(
      InternalAuditorService internalAuditorService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository) {
    this(internalAuditorService, passwordEncoder, cityRepository, null);
  }

  public InternalAuditorController(
      InternalAuditorService internalAuditorService, PasswordEncoder passwordEncoder) {
    this(internalAuditorService, passwordEncoder, null, null);
  }

  private String resolveTargetPmEmail(String filter, Long pmId) {
    if (!com.adjectus.auditops.security.SecurityUtils.isCurrentUserBusinessHead()) {
      return null;
    }
    Long targetPmId = pmId;
    if (targetPmId == null && filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        tools.jackson.databind.JsonNode node = mapper.readTree(filter);
        if (node.has("pmId") && !node.get("pmId").isNull()) {
          targetPmId = node.get("pmId").asLong();
        }
      } catch (Exception ignored) {
      }
    }
    if (targetPmId != null && projectMgrRepo != null) {
      return projectMgrRepo
          .findById(targetPmId)
          .map(com.adjectus.auditops.auth.ProjectManager::getEmail)
          .orElse(null);
    }
    return null;
  }

  @GetMapping("/api/internal-auditors")
  public ResponseEntity<List<InternalAuditor>> getAll(
      HttpServletRequest request,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("q")) {
        q = root.get("q").asText(null);
      } else if (root.has("name")) {
        q = root.get("name").asText(null);
      }
    }

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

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

    Page<InternalAuditor> page =
        (q != null && !q.isBlank()) ? svc.getAllWithFilter(q, pageable) : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "internalAuditors " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/internal-auditors/{id}")
  public ResponseEntity<InternalAuditor> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map((auditor) -> ResponseEntity.ok().body(auditor))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/internal-auditors")
  public ResponseEntity<InternalAuditor> create(@RequestBody InternalAuditorRequest reqBody)
      throws URISyntaxException {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName(reqBody.name());
    auditor.setEmployeeCode(reqBody.employeeCode());
    auditor.setPhoneNum(reqBody.phoneNum());
    auditor.setEmail(reqBody.email());
    auditor.setLocation(reqBody.location());
    auditor.setVehicle(reqBody.vehicle());
    auditor.setRole("ROLE_AUDITOR");
    if (passwordEncoder != null) {
      auditor.setPassword(passwordEncoder.encode("password"));
    }

    InternalAuditor savedAuditor = svc.create(auditor);
    return ResponseEntity.created(new URI("/api/internal-auditors/" + savedAuditor.getId())).body(savedAuditor);
  }

  @PutMapping("/api/internal-auditors/{id}")
  public ResponseEntity<InternalAuditor> update(
      @PathVariable long id, @RequestBody InternalAuditorRequest reqBody) {
    Optional<InternalAuditor> auditorOptional = svc.getOne(id);

    if (auditorOptional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    InternalAuditor existingAuditor = auditorOptional.get();

    if (reqBody.name() != null) {
      existingAuditor.setName(reqBody.name());
    }
    if (reqBody.employeeCode() != null) {
      existingAuditor.setEmployeeCode(reqBody.employeeCode());
    }
    if (reqBody.phoneNum() != null) {
      existingAuditor.setPhoneNum(reqBody.phoneNum());
    }
    if (reqBody.email() != null) {
      existingAuditor.setEmail(reqBody.email());
    }
    if (reqBody.location() != null) {
      existingAuditor.setLocation(reqBody.location());
    }
    if (reqBody.vehicle() != null) {
      existingAuditor.setVehicle(reqBody.vehicle());
    }

    InternalAuditor updatedAuditor = svc.update(existingAuditor);
    return ResponseEntity.ok().body(updatedAuditor);
  }

  @DeleteMapping("/api/internal-auditors/{id}")
  public ResponseEntity<InternalAuditor> delete(@PathVariable long id) {
    Optional<InternalAuditor> auditorOptional = svc.getOne(id);

    if (auditorOptional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    svc.delete(auditorOptional.get());
    return ResponseEntity.ok().body(auditorOptional.get());
  }

  @GetMapping("/api/internal-auditors/workload")
  public ResponseEntity<List<InternalAuditorWorkload>> getWorkload(
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    DateRange dateRange = null;
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode filterNode = mapper.readTree(filter);
        if (filterNode.has("dateRange")) {
          JsonNode drNode = filterNode.get("dateRange");
          if (drNode.has("from") && drNode.has("to")) {
            dateRange =
                new DateRange(
                    java.time.LocalDate.parse(drNode.get("from").asText()),
                    java.time.LocalDate.parse(drNode.get("to").asText()));
          }
        }
      } catch (Exception ignored) {
      }
    }

    Sort sorting = null;
    if (sort != null && !sort.isBlank()) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }

    List<InternalAuditorWorkload> workloads =
        svc.getWorkload(sorting, dateRange, targetPmEmail);

    HttpHeaders headers = new HttpHeaders();
    long total = workloads.size();
    long end = total > 0 ? total - 1 : 0;
    headers.add("Content-Range", "internalAuditors " + 0 + "-" + end + "/" + total);

    return ResponseEntity.ok().headers(headers).body(workloads);
  }
}
