package com.adjectus.silver.service;

import com.adjectus.silver.entity.City;
import com.adjectus.silver.repository.CityRepository;
import com.adjectus.silver.util.CitySpecifications;
import java.util.List;
import java.util.Optional;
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
    return repo.findByNameContainingIgnoreCase(query != null ? query : "");
  }

  public Page<City> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<City> getAllWithFilters(
      String query, String zone, Boolean isMetro, Pageable pageable) {
    Specification<City> spec =
        Specification.where(CitySpecifications.search(query))
            .and(CitySpecifications.hasZone(zone))
            .and(CitySpecifications.hasIsMetro(isMetro));

    return repo.findAll(spec, pageable);
  }

  public Optional<City> getOne(long id) {
    return repo.findById(id);
  }

  public List<City> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public City create(City city) {
    return repo.save(city);
  }

  public City update(City city) {
    return repo.save(city);
  }

  public void delete(City city) {
    repo.delete(city);
  }
}
