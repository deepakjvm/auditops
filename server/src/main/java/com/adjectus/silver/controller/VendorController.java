package com.adjectus.silver.controller;

import com.adjectus.silver.dto.filter.DateRange;
import com.adjectus.silver.dto.request.VendorRequest;
import com.adjectus.silver.dto.response.VendorWorkload;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VariableRepository;
import com.adjectus.silver.service.VendorService;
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
import org.springframework.transaction.annotation.Transactional;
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

@RestController
public class VendorController {
  private final VendorService svc;
  private final VariableRepository variableRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  public VendorController(VendorService vendorService, VariableRepository variableRepository) {
    this.svc = vendorService;
    this.variableRepo = variableRepository;
  }

  @GetMapping("/api/vendors")
  public ResponseEntity<List<Vendor>> getAll(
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

    Page<Vendor> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, pageable)
            : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "vendors " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/vendors")
  @Transactional
  public ResponseEntity<Vendor> create(@RequestBody VendorRequest reqBody)
      throws URISyntaxException {
    Vendor createdVendor = svc.create(new Vendor(null, reqBody.name(), reqBody.phoneNum()));

    List<VendorRequest.VariableItem> varItems = reqBody.extractVariables();
    for (VendorRequest.VariableItem vItem : varItems) {
      if (!vItem.name().isBlank()) {
        Variable variable = new Variable(null, vItem.name(), vItem.phoneNum(), createdVendor);
        variableRepo.save(variable);
        createdVendor.getVariables().add(variable);
      }
    }

    return ResponseEntity.created(new URI("/api/vendors/" + createdVendor.getId()))
        .body(createdVendor);
  }

  @PutMapping("/api/vendors/{id}")
  @Transactional
  public ResponseEntity<Vendor> update(
      @PathVariable long id, @RequestBody VendorRequest reqBody) {
    Optional<Vendor> optional = svc.getOne(id);

    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Vendor vendor = optional.get();
    vendor.setName(reqBody.name());
    vendor.setPhoneNum(reqBody.phoneNum());

    if (reqBody.variables() != null) {
      List<VendorRequest.VariableItem> varItems = reqBody.extractVariables();
      for (VendorRequest.VariableItem vItem : varItems) {
        boolean exists =
            vendor.getVariables().stream()
                .anyMatch(v -> v.getName().equalsIgnoreCase(vItem.name()));
        if (!exists && !vItem.name().isBlank()) {
          Variable newVar = new Variable(null, vItem.name(), vItem.phoneNum(), vendor);
          variableRepo.save(newVar);
          vendor.getVariables().add(newVar);
        }
      }
    }

    Vendor updatedVendor = svc.update(vendor);
    return ResponseEntity.ok().body(updatedVendor);
  }

  @DeleteMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> delete(@PathVariable long id) {
    Optional<Vendor> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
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

  @GetMapping("/api/vendors/workload")
  public ResponseEntity<List<VendorWorkload>> getVendorWorkload(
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
    List<VendorWorkload> list = svc.getVendorWorkload(sorting, dateRange);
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
    headers.add("Content-Range", "variableWorkloads " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(list);
  }
}
