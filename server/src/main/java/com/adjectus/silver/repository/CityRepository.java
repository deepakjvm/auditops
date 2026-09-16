package com.adjectus.silver.repository;

import com.adjectus.silver.entity.City;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CityRepository extends JpaRepository<City, Long>, JpaSpecificationExecutor<City> {
  List<City> findAll();

  Optional<City> findByName(String name);

  List<City> findByNameContainingIgnoreCase(String query);

  List<City> findByIdIn(List<Long> ids);
}
