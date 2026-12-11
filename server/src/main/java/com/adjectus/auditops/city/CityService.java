package com.adjectus.auditops.city;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class CityService {
  private final CityRepository repo;

  public CityService(CityRepository cityRepository) {
    this.repo = cityRepository;
  }

  public List<City> getAll() {
    return repo.findAll();
  }

  public List<City> getAllWithFilters(String query) {
    if (query == null || query.isBlank()) {
      return repo.findAll();
    }
    String canonical = CityFuzzySearchService.resolveHistoricalName(query);
    if (canonical != null && !canonical.equalsIgnoreCase(query.trim())) {
      List<City> byCanonical = repo.findByNameContainingIgnoreCase(canonical);
      List<City> direct = repo.findByNameContainingIgnoreCase(query.trim());
      Set<Long> seenIds = new HashSet<>();
      List<City> combined = new ArrayList<>();
      for (City c : byCanonical) {
        if (c.getId() != null && seenIds.add(c.getId())) {
          combined.add(c);
        }
      }
      for (City c : direct) {
        if (c.getId() != null && seenIds.add(c.getId())) {
          combined.add(c);
        }
      }
      return combined;
    }
    return repo.findByNameContainingIgnoreCase(query);
  }

  public Page<City> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<City> getAllWithFilters(
      String query, String zone, Boolean isMetro, Pageable pageable) {
    return getAllWithFilters(query, zone, isMetro, null, pageable);
  }

  public Page<City> getAllWithFilters(
      String query,
      String zone,
      Boolean isMetro,
      java.util.Map<String, tools.jackson.databind.JsonNode> gridFilters,
      Pageable pageable) {
    Specification<City> spec =
        Specification.where(CitySpecifications.search(query))
            .and(CitySpecifications.hasZone(zone))
            .and(CitySpecifications.hasIsMetro(isMetro))
            .and(CitySpecifications.withGridFilters(gridFilters));

    return repo.findAll(spec, pageable);
  }

  public Optional<City> getOne(long id) {
    return repo.findById(id);
  }

  public List<City> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public City create(City city) {
    normalizeCityName(city);
    return repo.save(city);
  }

  public City update(City city) {
    normalizeCityName(city);
    return repo.save(city);
  }

  private void normalizeCityName(City city) {
    if (city != null && city.getName() != null) {
      String canonical = CityFuzzySearchService.resolveHistoricalName(city.getName());
      if (canonical != null) {
        city.setName(canonical);
      }
    }
  }

  public void delete(City city) {
    repo.delete(city);
  }
}
