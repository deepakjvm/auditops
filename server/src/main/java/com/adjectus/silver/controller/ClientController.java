package com.adjectus.silver.controller;

import com.adjectus.silver.dto.request.ClientRequest;
import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.repository.BrandRepository;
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
public class ClientController {
  private final ClientService svc;
  private final BrandRepository brandRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ClientController(ClientService clientService, BrandRepository brandRepository) {
    this.svc = clientService;
    this.brandRepo = brandRepository;
  }

  @GetMapping("/api/clients")
  public ResponseEntity<List<Client>> getAll(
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

    Page<Client> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, pageable)
            : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "clients " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/clients/{id}")
  public ResponseEntity<Client> getOne(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok().body(optional.get());
  }

  @PostMapping("/api/clients")
  @Transactional
  public ResponseEntity<Client> create(@RequestBody ClientRequest reqBody)
      throws URISyntaxException {
    String rbm = reqBody.regionalBizMgr() != null ? reqBody.regionalBizMgr() : "";
    String rbmNum = reqBody.rbmNum() != null ? reqBody.rbmNum() : "";
    Client createdClient =
        svc.create(new Client(null, reqBody.name(), rbm, rbmNum));

    List<String> brandNames = reqBody.extractBrandNames();
    for (String brandName : brandNames) {
      if (!brandName.isBlank()) {
        Brand brand = new Brand(null, brandName, createdClient);
        brandRepo.save(brand);
        createdClient.getBrands().add(brand);
      }
    }

    return ResponseEntity.created(new URI("/api/clients/" + createdClient.getId()))
        .body(createdClient);
  }

  @PutMapping("/api/clients/{id}")
  @Transactional
  public ResponseEntity<Client> update(
      @PathVariable long id, @RequestBody ClientRequest reqBody) {
    Optional<Client> optional = svc.getOne(id);

    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Client client = optional.get();
    client.setName(reqBody.name());
    client.setRegionalBizMgr(reqBody.regionalBizMgr());
    client.setRbmNum(reqBody.rbmNum());

    if (reqBody.brands() != null) {
      List<String> newBrandNames = reqBody.extractBrandNames();
      // Add any brand names not already in client.getBrands()
      for (String bName : newBrandNames) {
        boolean exists =
            client.getBrands().stream().anyMatch(b -> b.getName().equalsIgnoreCase(bName));
        if (!exists && !bName.isBlank()) {
          Brand newBrand = new Brand(null, bName, client);
          brandRepo.save(newBrand);
          client.getBrands().add(newBrand);
        }
      }
    }

    Client updatedClient = svc.update(client);
    return ResponseEntity.ok().body(updatedClient);
  }

  @DeleteMapping("/api/clients/{id}")
  public ResponseEntity<Client> delete(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
