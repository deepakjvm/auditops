package com.adjectus.auditops.vendor;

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
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.vendor.dto.VariableRequest;

@RestController
public class VariableController {
  private final VariableService svc;
  private final VendorService vendorSvc;
  private final AssignedAgentRepository assignedAgentRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  public VariableController(
      VariableService variableService,
      VendorService vendorService,
      AssignedAgentRepository assignedAgentRepo) {
    this.svc = variableService;
    this.vendorSvc = vendorService;
    this.assignedAgentRepo = assignedAgentRepo;
  }

  private void populateCompletedAudits(List<Variable> list) {
    if (list == null || list.isEmpty()) return;
    List<Long> completedIds = assignedAgentRepo.findVariableIdsWithCompletedAudits();
    Set<Long> completedSet = new HashSet<>(completedIds);
    for (Variable var : list) {
      var.setHasCompletedAudits(completedSet.contains(var.getId()));
    }
  }

  @GetMapping("/api/variables")
  public ResponseEntity<List<Variable>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    // If no RA query params provided, return all for simple calls
    if (range == null && sort == null && filter == null) {
      List<Variable> all = svc.getAll();
      populateCompletedAudits(all);
      HttpHeaders headers = new HttpHeaders();
      headers.add("Content-Range", "variables 0-" + all.size() + "/" + all.size());
      return ResponseEntity.ok().headers(headers).body(all);
    }

    Long vendorId = null;
    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        List<Variable> list = svc.getMany(ids);
        populateCompletedAudits(list);
        return ResponseEntity.ok().body(list);
      }
      if (root.has("vendorIds") && root.get("vendorIds").isArray()) {
        List<Long> vIds = mapper.convertValue(root.get("vendorIds"), new TypeReference<List<Long>>() {});
        List<Variable> list = svc.getByVendorIds(vIds);
        populateCompletedAudits(list);
        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Range", "variables 0-" + list.size() + "/" + list.size());
        return ResponseEntity.ok().headers(headers).body(list);
      }
      if (root.has("vendorId")) {
        vendorId = root.get("vendorId").asLong();
      } else if (root.has("vendor_id")) {
        vendorId = root.get("vendor_id").asLong();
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
            : Sort.by("name").ascending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Variable> page = svc.getAllWithFilters(vendorId, q, pageable);
    populateCompletedAudits(page.getContent());

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "variables " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/variables/{id}")
  public ResponseEntity<Variable> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(
            var -> {
              var.setHasCompletedAudits(assignedAgentRepo.hasCompletedAudits(var.getId()));
              return ResponseEntity.ok(var);
            })
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/variables")
  public ResponseEntity<Variable> create(@RequestBody VariableRequest req)
      throws URISyntaxException {
    if (req.name() == null || req.name().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
    }
    if (req.vendorId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor is required");
    }
    Vendor vendor =
        vendorSvc
            .getOne(req.vendorId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor not found"));

    Variable variable =
        new Variable(
            null,
            req.name().trim(),
            req.phoneNum() != null && !req.phoneNum().isBlank() ? req.phoneNum().trim() : null,
            vendor);
    variable.setLocation(req.location() != null ? req.location().trim() : null);
    variable.setEmail(req.email() != null ? req.email().trim() : null);
    Variable created = svc.create(variable);
    return ResponseEntity.created(new URI("/api/variables/" + created.getId())).body(created);
  }

  @PutMapping("/api/variables/{id}")
  public ResponseEntity<Variable> update(@PathVariable long id, @RequestBody VariableRequest req) {
    Optional<Variable> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Variable variable = optional.get();
    if (req.name() != null) {
      if (req.name().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name cannot be blank");
      }
      variable.setName(req.name().trim());
    }
    if (req.phoneNum() != null) {
      variable.setPhoneNum(!req.phoneNum().isBlank() ? req.phoneNum().trim() : null);
    }
    if (req.vendorId() != null) {
      Vendor vendor =
          vendorSvc
              .getOne(req.vendorId())
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor not found"));
      variable.setVendor(vendor);
    }
    if (req.location() != null) {
      variable.setLocation(req.location().trim());
    }
    if (req.email() != null) {
      variable.setEmail(req.email().trim());
    }
    Variable updated = svc.update(variable);
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping("/api/variables/{id}")
  public ResponseEntity<Variable> delete(@PathVariable long id) {
    Optional<Variable> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    if (assignedAgentRepo.hasCompletedAudits(id)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot delete vendor agent who has completed audits");
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
