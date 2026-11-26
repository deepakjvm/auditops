package com.adjectus.auditops.internalauditor;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.AuditRepository;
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
  private final AuditRepository auditRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public InternalAuditorController(
      InternalAuditorService internalAuditorService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          AuditRepository auditRepo) {
    this.svc = internalAuditorService;
    this.passwordEncoder = passwordEncoder;
    this.cityRepo = cityRepository;
    this.projectMgrRepo = projectMgrRepo;
    this.auditRepo = auditRepo;
  }

  public InternalAuditorController(
      InternalAuditorService internalAuditorService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo) {
    this(internalAuditorService, passwordEncoder, cityRepository, projectMgrRepo, null);
  }

  public InternalAuditorController(
      InternalAuditorService internalAuditorService,
      PasswordEncoder passwordEncoder,
      CityRepository cityRepository) {
    this(internalAuditorService, passwordEncoder, cityRepository, null, null);
  }

  public InternalAuditorController(
      InternalAuditorService internalAuditorService, PasswordEncoder passwordEncoder) {
    this(internalAuditorService, passwordEncoder, null, null, null);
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
    Boolean activeFilter = null;
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    Boolean includePmsFilter = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("active") && !root.get("active").isNull()) {
        activeFilter = root.get("active").asBoolean();
      }
      if (root.has("isOyo") && !root.get("isOyo").isNull()) {
        oyoFilter = root.get("isOyo").asBoolean();
      }
      if (root.has("includePms") && !root.get("includePms").isNull()) {
        includePmsFilter = root.get("includePms").asBoolean();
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
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, activeFilter, oyoFilter, includePmsFilter, pageable)
            : svc.getAll(activeFilter, oyoFilter, includePmsFilter, pageable);

    if (auditRepo != null) {
      List<Long> ongoingAuditorIds = auditRepo.findInternalAuditorIdsWithOngoingAudits();
      Set<Long> ongoingSet = new HashSet<>(ongoingAuditorIds);
      for (InternalAuditor ia : page.getContent()) {
        ia.setHasOngoingAudits(ongoingSet.contains(ia.getId()));
      }
    }

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "internalAuditors " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/internal-auditors/{id}")
  public ResponseEntity<InternalAuditor> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map((auditor) -> {
          if (auditRepo != null) {
            auditor.setHasOngoingAudits(auditRepo.hasOngoingAuditsForInternalAuditor(id));
          }
          return ResponseEntity.ok().body(auditor);
        })
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/internal-auditors")
  public ResponseEntity<InternalAuditor> create(@RequestBody InternalAuditorRequest reqBody)
      throws URISyntaxException {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName(reqBody.name());
    auditor.setEmployeeCode(reqBody.employeeCode());
    auditor.setPhoneNum(reqBody.phoneNum());
    auditor.setEmail(reqBody.email() != null ? reqBody.email().trim().toLowerCase() : null);
    auditor.setLocation(reqBody.location());
    auditor.setVehicle(reqBody.vehicle());
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword(null);
    auditor.setActive(reqBody.active() != null ? reqBody.active() : true);
    auditor.setIsOyo(reqBody.isOyo() != null ? reqBody.isOyo() : com.adjectus.auditops.security.SecurityUtils.isCurrentUserOyoPm());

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
      existingAuditor.setEmail(reqBody.email().trim().toLowerCase());
    }
    if (reqBody.location() != null) {
      existingAuditor.setLocation(reqBody.location());
    }
    if (reqBody.vehicle() != null) {
      existingAuditor.setVehicle(reqBody.vehicle());
    }
    if (reqBody.active() != null && !reqBody.active()) {
      if (auditRepo != null && auditRepo.hasOngoingAuditsForInternalAuditor(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark internal auditor inactive because they are assigned to ongoing audits.");
      }
      existingAuditor.setActive(false);
    } else if (reqBody.active() != null) {
      existingAuditor.setActive(reqBody.active());
    }
    if (reqBody.isOyo() != null) {
      existingAuditor.setIsOyo(reqBody.isOyo());
    }

    InternalAuditor updatedAuditor = svc.update(existingAuditor);
    if (auditRepo != null) {
      updatedAuditor.setHasOngoingAudits(auditRepo.hasOngoingAuditsForInternalAuditor(id));
    }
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
        JsonNode drNode = null;
        if (filterNode.has("dateRange")) {
          drNode = filterNode.get("dateRange");
        } else if (filterNode.has("scheduledDateRange")) {
          drNode = filterNode.get("scheduledDateRange");
        }
        if (drNode != null && drNode.has("from") && drNode.has("to")) {
          dateRange =
              new DateRange(
                  java.time.LocalDate.parse(drNode.get("from").asText()),
                  java.time.LocalDate.parse(drNode.get("to").asText()));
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

    Boolean effectiveOyo = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode node = mapper.readTree(filter);
        if (node.has("isOyo") && !node.get("isOyo").isNull()) {
          effectiveOyo = node.get("isOyo").asBoolean();
        }
      } catch (Exception ignored) {
      }
    }
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (effectiveOyo == null && oyoFilter != null) {
      effectiveOyo = oyoFilter;
    }
    if (effectiveOyo != null) {
      final Boolean finalOyo = effectiveOyo;
      workloads = workloads.stream().filter(w -> {
        Optional<InternalAuditor> opt = svc.getOne(w.id());
        return opt.isPresent() && (finalOyo ? Boolean.TRUE.equals(opt.get().getIsOyo()) : !Boolean.TRUE.equals(opt.get().getIsOyo()));
      }).toList();
    }

    HttpHeaders headers = new HttpHeaders();
    long total = workloads.size();
    long end = total > 0 ? total - 1 : 0;
    headers.add("Content-Range", "internalAuditors " + 0 + "-" + end + "/" + total);

    return ResponseEntity.ok().headers(headers).body(workloads);
  }

  @GetMapping("/api/internal-auditors/gantt")
  public ResponseEntity<List<com.adjectus.auditops.internalauditor.dto.InternalAuditorGanttRow>> getGantt(
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
      @RequestParam(required = false) Boolean isOyo,
      @RequestParam(required = false) Long pmId) {
    java.time.LocalDate start = startDate != null ? startDate : java.time.LocalDate.now().minusDays(2);
    java.time.LocalDate end = endDate != null ? endDate : start.plusDays(13);
    Boolean effectiveOyo = isOyo;
    if (effectiveOyo == null && com.adjectus.auditops.security.SecurityUtils.isCurrentUserOyoPm()) {
      effectiveOyo = true;
    }
    List<com.adjectus.auditops.internalauditor.dto.InternalAuditorGanttRow> data =
        svc.getGanttData(start, end, effectiveOyo, pmId);
    return ResponseEntity.ok(data);
  }
}
