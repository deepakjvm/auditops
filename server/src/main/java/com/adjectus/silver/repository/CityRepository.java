package com.adjectus.silver.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.City;

@RestController
public interface CityRepository extends CrudRepository<City, Long> {
  List<City> findAll();
  Optional<City> findByName(String name);
  List<City> findByNameContainingIgnoreCase(String query);
}
