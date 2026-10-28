package com.adjectus.auditops.projectmanager;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.projectmanager.dto.ProjectManagerRequest;

@RestController
@RequiredArgsConstructor
public class ProjectManagerController {
  private final ProjectManagerService svc;
  private final AuditRepository auditRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @GetMapping("/api/project-managers")
  public ResponseEntity<List<ProjectManager>> getAll(
      HttpServletRequest request,
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;
    Boolean activeFilter = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("active") && !root.get("active").isNull()) {
        activeFilter = root.get("active").asBoolean();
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

    Page<ProjectManager> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, activeFilter, pageable)
            : svc.getAll(activeFilter, pageable);

    List<Long> ongoingPmIds = auditRepo.findProjectManagerIdsWithOngoingAudits();
    Set<Long> ongoingSet = new HashSet<>(ongoingPmIds);
    for (ProjectManager pm : page.getContent()) {
      pm.setHasOngoingAudits(ongoingSet.contains(pm.getId()));
    }

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "projectManagers " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManager> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(pm -> {
          pm.setHasOngoingAudits(auditRepo.hasOngoingAuditsForProjectManager(id));
          return ResponseEntity.ok().body(pm);
        })
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/project-managers")
  public ResponseEntity<ProjectManager> create(@RequestBody ProjectManagerRequest reqBody)
      throws URISyntaxException {
    ProjectManager pm = new ProjectManager();
    pm.setName(reqBody.name());
    pm.setEmployeeCode(reqBody.employeeCode());
    pm.setPhoneNum(reqBody.phoneNum());
    pm.setEmail(reqBody.email() != null ? reqBody.email().trim().toLowerCase() : null);
    pm.setRole("ROLE_PROJECT_MANAGER");
    pm.setPassword(null);
    pm.setActive(reqBody.active() != null ? reqBody.active() : true);
    pm.setIsOyo(reqBody.isOyo() != null ? reqBody.isOyo() : false);

    ProjectManager savedPm = svc.create(pm);
    return ResponseEntity.created(new URI("/api/project-managers/" + savedPm.getId())).body(savedPm);
  }

  @PutMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManager> update(
      @PathVariable long id, @RequestBody ProjectManagerRequest reqBody) {
    Optional<ProjectManager> pmOptional = svc.getOne(id);

    if (pmOptional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    ProjectManager existingPm = pmOptional.get();

    if (reqBody.name() != null) {
      existingPm.setName(reqBody.name());
    }
    if (reqBody.employeeCode() != null) {
      existingPm.setEmployeeCode(reqBody.employeeCode());
    }
    if (reqBody.phoneNum() != null) {
      existingPm.setPhoneNum(reqBody.phoneNum());
    }
    if (reqBody.email() != null) {
      existingPm.setEmail(reqBody.email().trim().toLowerCase());
    }
    if (reqBody.isOyo() != null) {
      existingPm.setIsOyo(reqBody.isOyo());
    }
    if (reqBody.active() != null && !reqBody.active()) {
      if (auditRepo.hasOngoingAuditsForProjectManager(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark project manager inactive because they have created audits that are not completed.");
      }
      existingPm.setActive(false);
    } else if (reqBody.active() != null) {
      existingPm.setActive(reqBody.active());
    }

    ProjectManager updatedPm = svc.update(existingPm);
    updatedPm.setHasOngoingAudits(auditRepo.hasOngoingAuditsForProjectManager(id));
    return ResponseEntity.ok().body(updatedPm);
  }

  @DeleteMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManager> delete(@PathVariable long id) {
    Optional<ProjectManager> pmOptional = svc.getOne(id);

    if (pmOptional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    svc.delete(pmOptional.get());
    return ResponseEntity.ok().body(pmOptional.get());
  }
}
