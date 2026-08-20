package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.City;
import com.adjectus.silver.repository.CityRepository;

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
}
