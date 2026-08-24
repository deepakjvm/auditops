package com.adjectus.silver.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.City;

public interface CityRepository extends JpaRepository<City, Long> {
  List<City> findAll();
  Optional<City> findByName(String name);
  List<City> findByNameContainingIgnoreCase(String query);
}
