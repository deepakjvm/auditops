package com.adjectus.silver.controller;

import com.adjectus.silver.dto.request.VendorRequest;
import com.adjectus.silver.dto.response.VendorWorkload;
import com.adjectus.silver.entity.Vendor;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VendorController {
  private final VendorService svc;

  public VendorController(VendorService vendorService) {
    this.svc = vendorService;
  }

  @GetMapping("/api/vendors")
  public ResponseEntity<List<Vendor>> getAll(
      @RequestParam String range, @RequestParam String sort, @RequestParam String filter)
      throws Exception {
    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Vendor> page = svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "vendors "
            + rangeValues[0]
            + "-"
            + (rangeValues[0] + page.getNumberOfElements() - 1)
            + "/"
            + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map((vendor) -> ResponseEntity.ok().body(vendor))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/vendors")
  public ResponseEntity<Vendor> create(@RequestBody VendorRequest reqBody)
      throws URISyntaxException {
    Vendor createdEmployee = svc.create(new Vendor(null, reqBody.name(), reqBody.phoneNum()));
    return ResponseEntity.created(new URI("/api/vendors/" + createdEmployee.getId()))
        .body(createdEmployee);
  }

  @PutMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> update(@PathVariable long id, @RequestBody VendorRequest reqBody)
      throws URISyntaxException {
    Optional<Vendor> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Vendor updatedAuditor = svc.update(new Vendor(id, reqBody.name(), reqBody.phoneNum()));
    return ResponseEntity.ok().body(updatedAuditor);
  }

  @DeleteMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> delete(@PathVariable long id) {
    Optional<Vendor> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }

  @GetMapping("/api/vendors/workload")
  public ResponseEntity<List<VendorWorkload>> getVendorWorkload() {
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "variableWorkloads 0-20/20");

    return ResponseEntity.ok().headers(headers).body(svc.getVendorWorkload());
  }
}
