package com.adjectus.auditops.freelancer;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
@RequiredArgsConstructor
public class FreelancerController {
  private final FreelancerService svc;
  private final PasswordEncoder passwordEncoder;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final com.adjectus.auditops.audit.AuditRepository auditRepo;
  private final com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo;
  private final com.adjectus.auditops.auth.BusinessHeadRepository businessHeadRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  private void populateCreator(Freelancer fl) {
    if (fl.getCreatedAt() == null) {
      fl.setCreatedAt(java.time.LocalDateTime.now());
    }
    if (fl.getIsOyo() == null || !fl.getIsOyo()) {
      fl.setIsOyo(com.adjectus.auditops.security.SecurityUtils.isCurrentUserOyoPm());
    }
    com.adjectus.auditops.security.SecurityUtils.getCurrentUserEmail()
        .ifPresent(
            email -> {
              fl.setCreatedByEmail(email);
              if (projectMgrRepo != null) {
                projectMgrRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(pm -> fl.setCreatedByName(pm.getName()));
              }
              if (fl.getCreatedByName() == null && businessHeadRepo != null) {
                businessHeadRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(bh -> fl.setCreatedByName(bh.getName()));
              }
              if (fl.getCreatedByName() == null) {
                fl.setCreatedByName(email);
              }
            });
  }

  private void populateCompletedAudits(List<Freelancer> list) {
    if (list == null || list.isEmpty()) return;
    List<Long> completedIds = assignedFreelancerRepo.findFreelancerIdsWithCompletedAudits();
    Set<Long> completedSet = new HashSet<>(completedIds);
    List<Long> ongoingIds = auditRepo != null ? auditRepo.findFreelancerIdsWithOngoingAudits() : List.of();
    Set<Long> ongoingSet = new HashSet<>(ongoingIds);
    for (Freelancer fl : list) {
      fl.setHasCompletedAudits(completedSet.contains(fl.getId()));
      fl.setHasOngoingAudits(ongoingSet.contains(fl.getId()));
    }
  }

  @GetMapping("/api/freelancers")
  public ResponseEntity<List<Freelancer>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;
    Boolean activeFilter = null;
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        List<Freelancer> list = svc.getMany(ids);
        if (Boolean.TRUE.equals(oyoFilter)) {
          list = list.stream().filter(fl -> Boolean.TRUE.equals(fl.getIsOyo())).toList();
        } else if (Boolean.FALSE.equals(oyoFilter)) {
          list = list.stream().filter(fl -> !Boolean.TRUE.equals(fl.getIsOyo())).toList();
        }
        populateCompletedAudits(list);
        return ResponseEntity.ok().body(list);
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

    Page<Freelancer> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, activeFilter, oyoFilter, pageable)
            : svc.getAll(activeFilter, oyoFilter, pageable);
    populateCompletedAudits(page.getContent());

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "freelancers " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/freelancers/{id}")
  public ResponseEntity<Freelancer> getOne(@PathVariable long id) {
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    return svc.getOne(id)
        .filter(
            fl -> {
              if (Boolean.TRUE.equals(oyoFilter)) {
                return Boolean.TRUE.equals(fl.getIsOyo());
              } else if (Boolean.FALSE.equals(oyoFilter)) {
                return !Boolean.TRUE.equals(fl.getIsOyo());
              }
              return true;
            })
        .map(
            fl -> {
              fl.setHasCompletedAudits(assignedFreelancerRepo.hasCompletedAudits(fl.getId()));
              if (auditRepo != null) {
                fl.setHasOngoingAudits(auditRepo.hasOngoingAuditsForFreelancer(fl.getId()));
              }
              return ResponseEntity.ok(fl);
            })
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/freelancers")
  public ResponseEntity<Freelancer> create(@RequestBody Map<String, Object> reqBody)
      throws URISyntaxException {
    String name = (String) reqBody.get("name");
    String phoneNum = (String) reqBody.get("phoneNum");
    if (name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
    }
    if (phoneNum == null || phoneNum.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phone number is required");
    }
    if (!reqBody.containsKey("fee") || reqBody.get("fee") == null || reqBody.get("fee").toString().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fee is required");
    }
    int fee;
    try {
      fee = Integer.parseInt(reqBody.get("fee").toString().trim());
      if (fee < 0) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fee cannot be negative");
      }
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid fee value");
    }

    Freelancer fl = new Freelancer();
    fl.setName(name.trim());
    fl.setPhoneNum(phoneNum.trim());
    fl.setFee(fee);
    if (reqBody.containsKey("email") && reqBody.get("email") != null) {
      String email = reqBody.get("email").toString().trim();
      fl.setEmail(email.isEmpty() ? null : email);
    }
    if (reqBody.containsKey("location") && reqBody.get("location") != null) {
      String location = reqBody.get("location").toString().trim();
      fl.setLocation(location.isEmpty() ? null : location);
    }
    fl.setRole("ROLE_AUDITOR");
    fl.setPassword(null);
    if (reqBody.containsKey("active") && reqBody.get("active") != null) {
      fl.setActive(Boolean.parseBoolean(reqBody.get("active").toString()));
    } else {
      fl.setActive(true);
    }
    populateCreator(fl);
    Freelancer created = svc.create(fl);
    return ResponseEntity.created(new URI("/api/freelancers/" + created.getId())).body(created);
  }

  @PutMapping("/api/freelancers/{id}")
  public ResponseEntity<Freelancer> update(
      @PathVariable long id, @RequestBody Map<String, Object> reqBody) {
    Optional<Freelancer> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (Boolean.TRUE.equals(oyoFilter) && !Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (Boolean.FALSE.equals(oyoFilter) && Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    Freelancer fl = optional.get();
    if (reqBody.containsKey("name")) {
      String name = (String) reqBody.get("name");
      if (name == null || name.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name cannot be blank");
      }
      fl.setName(name.trim());
    }
    if (reqBody.containsKey("phoneNum")) {
      String phoneNum = (String) reqBody.get("phoneNum");
      if (phoneNum == null || phoneNum.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phone number cannot be blank");
      }
      fl.setPhoneNum(phoneNum.trim());
    }
    if (reqBody.containsKey("fee")) {
      Object feeObj = reqBody.get("fee");
      if (feeObj == null || feeObj.toString().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fee cannot be blank");
      }
      try {
        int fee = Integer.parseInt(feeObj.toString().trim());
        if (fee < 0) {
          throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fee cannot be negative");
        }
        fl.setFee(fee);
      } catch (NumberFormatException e) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid fee value");
      }
    }
    if (reqBody.containsKey("email")) {
      Object emailObj = reqBody.get("email");
      if (emailObj == null || emailObj.toString().isBlank()) {
        fl.setEmail(null);
      } else {
        fl.setEmail(emailObj.toString().trim());
      }
    }
    if (reqBody.containsKey("location")) {
      Object locObj = reqBody.get("location");
      if (locObj == null || locObj.toString().isBlank()) {
        fl.setLocation(null);
      } else {
        fl.setLocation(locObj.toString().trim());
      }
    }
    if (reqBody.containsKey("active")) {
      Object actObj = reqBody.get("active");
      if (actObj != null) {
        boolean targetActive = Boolean.parseBoolean(actObj.toString());
        if (!targetActive && auditRepo != null && auditRepo.hasOngoingAuditsForFreelancer(id)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Cannot mark freelancer inactive because they are assigned to ongoing audits.");
        }
        fl.setActive(targetActive);
      }
    }
    Freelancer updated = svc.update(fl);
    if (auditRepo != null) {
      updated.setHasOngoingAudits(auditRepo.hasOngoingAuditsForFreelancer(id));
    }
    return ResponseEntity.ok(updated);
  }

  @DeleteMapping("/api/freelancers/{id}")
  public ResponseEntity<Freelancer> delete(@PathVariable long id) {
    Optional<Freelancer> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (Boolean.TRUE.equals(oyoFilter) && !Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (Boolean.FALSE.equals(oyoFilter) && Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (assignedFreelancerRepo.hasCompletedAudits(id)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot delete freelancer who has completed audits");
    }
    svc.delete(optional.get());
    return ResponseEntity.ok(optional.get());
  }
}
