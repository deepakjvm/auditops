package com.adjectus.silver.controller;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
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

import com.adjectus.silver.service.ClientService;
import com.adjectus.silver.util.RaQueryParser;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.Client;
import com.adjectus.silver.dto.ClientRequest;

@RestController
public class ClientController {
  private final ClientService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public ClientController(ClientService auditorService) {
    this.svc = auditorService;
  }

  @GetMapping("/api/clients")
  public ResponseEntity<List<Client>> getAll(@RequestParam(required = false) String range,
      @RequestParam(required = false) String sort, @RequestParam(required = false) String filter) throws Exception {
    if (!filter.equals("{}")) {
      System.out.println(filter);
      JsonNode root = mapper.readTree(filter);
      Map.Entry<String, JsonNode> entry = root.properties().iterator().next();
      if (entry.getKey().equals("id")) {
        List<Long> ids = mapper.convertValue(entry.getValue(), new TypeReference<List<Long>>() {
        });
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
    }

    long[] rangeValues = RaQueryParser.parseRange(range);
    Sort sorting = RaQueryParser.parseSort(sort);

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);

    Pageable pageable = PageRequest.of(
        (int) (offset / limit),
        limit,
        sorting);

    Page<Client> page = svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    headers.add(
        "Content-Range",
        "auditors " + rangeValues[0] + "-" +
            (rangeValues[0] + page.getNumberOfElements() - 1) +
            "/" + page.getTotalElements());

    return ResponseEntity
        .ok()
        .headers(headers)
        .body(page.getContent());
  }

  @GetMapping("/api/clients/{id}")
  public ResponseEntity<Client> getOne(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      return ResponseEntity
          .notFound()
          .build();
    }
    return ResponseEntity
        .ok()
        .body(optional.get());
  }

  @PostMapping("/api/clients")
  public ResponseEntity<Client> create(@RequestBody ClientRequest reqBody) throws URISyntaxException {
    Client createdClient = svc.create(new Client(
        null,
        reqBody.name(),
        reqBody.regionalBizMgr(),
        reqBody.rbmNum()));
    return ResponseEntity.created(new URI("/api/clients/" + createdClient.getId()))
        .body(createdClient);
  }

  @PutMapping("/api/clients/{id}")
  public ResponseEntity<Client> update(@PathVariable long id, @RequestBody ClientRequest reqBody)
      throws URISyntaxException {
    Optional<Client> optional = svc.getOne(id);

    if (!optional.isPresent()) {
      return ResponseEntity.notFound().build();
    }

    Client updatedClient = svc.update(new Client(
        id,
        reqBody.name(),
        reqBody.regionalBizMgr(),
        reqBody.rbmNum()));
    return ResponseEntity.ok().body(updatedClient);
  }

  @DeleteMapping("/api/clients/{id}")
  public ResponseEntity<Client> delete(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (!optional.isPresent()) {
      ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
