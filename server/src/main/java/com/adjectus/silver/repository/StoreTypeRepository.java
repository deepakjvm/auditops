package com.adjectus.silver.repository;

import com.adjectus.silver.entity.StoreType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreTypeRepository extends JpaRepository<StoreType, Long> {
  Optional<StoreType> findByName(String name);
}
