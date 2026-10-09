package com.adjectus.auditops.freelancer;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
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
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
@RequiredArgsConstructor
public class FreelancerController {
  private final FreelancerService svc;
  private final CityRepository cityRepo;
  private final PasswordEncoder passwordEncoder;
  private static final ObjectMapper mapper = new ObjectMapper();

  @GetMapping("/api/freelancers")
  public ResponseEntity<List<Freelancer>> getAll(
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

    Page<Freelancer> page =
        (q != null && !q.isBlank()) ? svc.getAllWithFilter(q, pageable) : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "freelancers " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/freelancers/{id}")
  public ResponseEntity<Freelancer> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/freelancers")
  public ResponseEntity<Freelancer> create(@RequestBody Map<String, Object> reqBody)
      throws URISyntaxException {
    Freelancer fl = new Freelancer();
    if (reqBody.containsKey("name")) fl.setName((String) reqBody.get("name"));
    if (reqBody.containsKey("phoneNum")) fl.setPhoneNum((String) reqBody.get("phoneNum"));
    if (reqBody.containsKey("email")) fl.setEmail((String) reqBody.get("email"));
    fl.setRole("ROLE_AUDITOR");
    if (passwordEncoder != null) {
      fl.setPassword(passwordEncoder.encode("password"));
    }
    if (reqBody.containsKey("cityId") && reqBody.get("cityId") != null && cityRepo != null) {
      Long cityId = Long.parseLong(reqBody.get("cityId").toString());
      cityRepo.findById(cityId).ifPresent(fl::setCity);
    }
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
    Freelancer fl = optional.get();
    if (reqBody.containsKey("name")) fl.setName((String) reqBody.get("name"));
    if (reqBody.containsKey("phoneNum")) fl.setPhoneNum((String) reqBody.get("phoneNum"));
    if (reqBody.containsKey("email")) fl.setEmail((String) reqBody.get("email"));
    if (reqBody.containsKey("cityId") && cityRepo != null) {
      if (reqBody.get("cityId") != null) {
        Long cityId = Long.parseLong(reqBody.get("cityId").toString());
        fl.setCity(cityRepo.findById(cityId).orElse(null));
      } else {
        fl.setCity(null);
      }
    }
    return ResponseEntity.ok(svc.update(fl));
  }

  @DeleteMapping("/api/freelancers/{id}")
  public ResponseEntity<Freelancer> delete(@PathVariable long id) {
    Optional<Freelancer> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok(optional.get());
  }
}
