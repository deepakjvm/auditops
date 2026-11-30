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
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.projectmanager.dto.ProjectManagerRequest;
import com.adjectus.auditops.projectmanager.dto.ProjectManagerResponse;

@RestController
@RequiredArgsConstructor
public class ProjectManagerController {
  private final ProjectManagerService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  @GetMapping("/api/project-managers")
  public ResponseEntity<List<ProjectManagerResponse>> getAll(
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
        return ResponseEntity.ok().body(svc.toResponses(svc.getMany(ids)));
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

    List<ProjectManagerResponse> responses = svc.toResponses(page.getContent());

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add(
        "Content-Range", "projectManagers " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(responses);
  }

  @GetMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManagerResponse> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(pm -> ResponseEntity.ok().body(svc.toResponse(pm)))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/project-managers")
  public ResponseEntity<ProjectManagerResponse> create(@RequestBody ProjectManagerRequest reqBody)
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
    return ResponseEntity.created(new URI("/api/project-managers/" + savedPm.getId()))
        .body(svc.toResponse(savedPm));
  }

  @PutMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManagerResponse> update(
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
      if (svc.hasOngoingAudits(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark project manager inactive because they have created audits that are not completed.");
      }
      existingPm.setActive(false);
    } else if (reqBody.active() != null) {
      existingPm.setActive(reqBody.active());
    }

    ProjectManager updatedPm = svc.update(existingPm);
    return ResponseEntity.ok().body(svc.toResponse(updatedPm));
  }

  @DeleteMapping("/api/project-managers/{id}")
  public ResponseEntity<ProjectManagerResponse> delete(@PathVariable long id) {
    Optional<ProjectManager> pmOptional = svc.getOne(id);

    if (pmOptional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    ProjectManager pm = pmOptional.get();
    svc.delete(pm);
    return ResponseEntity.ok().body(svc.toResponse(pm));
  }
}
