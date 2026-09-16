package com.adjectus.silver.controller;

import com.adjectus.silver.dto.request.BrandRequest;
import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.service.BrandService;
import com.adjectus.silver.service.ClientService;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
public class BrandController {
  private final BrandService svc;
  private final ClientService clientSvc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public BrandController(BrandService brandService, ClientService clientService) {
    this.svc = brandService;
    this.clientSvc = clientService;
  }

  @GetMapping("/api/brands")
  public ResponseEntity<List<Brand>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    Long clientId = null;
    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids =
            mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("clientId")) {
        clientId = root.get("clientId").asLong();
      } else if (root.has("client_id")) {
        clientId = root.get("client_id").asLong();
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
            : Sort.by("name").ascending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Brand> page = svc.getAllWithFilters(clientId, q, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "brands " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/brands/{id}")
  public ResponseEntity<Brand> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/brands")
  public ResponseEntity<Brand> create(@RequestBody BrandRequest req) throws URISyntaxException {
    Client client = null;
    if (req.clientId() != null) {
      Optional<Client> clientOpt = clientSvc.getOne(req.clientId());
      if (clientOpt.isPresent()) {
        client = clientOpt.get();
      }
    }
    Brand brand = new Brand(null, req.name(), client);
    Brand created = svc.create(brand);
    return ResponseEntity.created(new URI("/api/brands/" + created.getId())).body(created);
  }

  @PutMapping("/api/brands/{id}")
  public ResponseEntity<Brand> update(
      @PathVariable long id, @RequestBody BrandRequest req) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    brand.setName(req.name());
    if (req.clientId() != null) {
      Optional<Client> clientOpt = clientSvc.getOne(req.clientId());
      clientOpt.ifPresent(brand::setClient);
    }
    Brand updated = svc.update(brand);
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping("/api/brands/{id}")
  public ResponseEntity<Brand> delete(@PathVariable long id) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
