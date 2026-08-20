package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.CityService;

import tools.jackson.databind.ObjectMapper;

import com.adjectus.silver.entity.City;

@RestController
public class CityController {
  private final CityService svc;
  private static final ObjectMapper mapper = new ObjectMapper();

  public CityController(CityService cityService) {
    this.svc = cityService;
  }

  @GetMapping("/api/cities")
  public ResponseEntity<List<City>> getAll(@RequestParam String filter) {
    Filter filters = mapper.readValue(filter, Filter.class);

    List<City> cities = svc.getAllWithFilters(filters.q());

    HttpHeaders headers = new HttpHeaders();
    headers.add(
      "Content-Range",
      "cities " + "1" + "-" +
          cities.size() +
          "/" + cities.size());

    return ResponseEntity.ok().headers(headers).body(cities);
  }
}

record Filter(String q) {
}
