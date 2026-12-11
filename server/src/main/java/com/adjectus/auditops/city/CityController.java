package com.adjectus.auditops.city;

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
import com.adjectus.auditops.common.util.AgGridFilterSupport;
import com.adjectus.auditops.city.dto.CityRequest;
import com.adjectus.auditops.common.util.RaQueryParser;

@RestController
public class CityController {
  private final CityService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public CityController(CityService cityService) {
    this.svc = cityService;
  }

  @GetMapping("/api/cities")
  public ResponseEntity<List<City>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;
    String zone = null;
    Boolean isMetro = null;
    java.util.Map<String, JsonNode> gridFilters = java.util.Collections.emptyMap();

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("q") && !root.get("q").isNull()) {
        q = root.get("q").asText(null);
      } else if (root.has("name") && !root.get("name").isNull()) {
        q = root.get("name").asText(null);
      }
      if (root.has("zone") && !root.get("zone").isNull()) {
        zone = root.get("zone").asText(null);
      }
      if (root.has("isMetro") && !root.get("isMetro").isNull()) {
        isMetro = root.get("isMetro").asBoolean();
      }
      gridFilters = AgGridFilterSupport.parseGridFilters(root);
    }

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("name").ascending();
    if (sorting.getOrderFor("id") == null) {
      sorting = sorting.and(Sort.by(Sort.Order.asc("id")));
    }

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<City> page = svc.getAllWithFilters(q, zone, isMetro, gridFilters, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "cities " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/cities/{id}")
  public ResponseEntity<City> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/api/cities")
  public ResponseEntity<City> create(@RequestBody CityRequest req) throws URISyntaxException {
    String name = req.name() != null ? req.name().trim() : null;
    String canonical = CityFuzzySearchService.resolveHistoricalName(name);
    if (canonical != null) {
      name = canonical;
    }
    City city = new City();
    city.setName(name);
    city.setState(req.state());
    city.setZone(req.zone());
    city.setIsMetro(req.isMetro() != null ? req.isMetro() : false);
    city.setIsState(CityFuzzySearchService.isStateName(name));
    City created = svc.create(city);
    return ResponseEntity.created(new URI("/api/cities/" + created.getId())).body(created);
  }

  @PutMapping("/api/cities/{id}")
  public ResponseEntity<City> update(@PathVariable long id, @RequestBody CityRequest req) {
    Optional<City> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    City city = optional.get();
    String name = req.name() != null ? req.name().trim() : null;
    String canonical = CityFuzzySearchService.resolveHistoricalName(name);
    if (canonical != null) {
      name = canonical;
    }
    city.setName(name);
    city.setState(req.state());
    city.setZone(req.zone());
    if (req.isMetro() != null) {
      city.setIsMetro(req.isMetro());
    }
    City updated = svc.update(city);
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping("/api/cities/{id}")
  public ResponseEntity<City> delete(@PathVariable long id) {
    Optional<City> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
  }
}
