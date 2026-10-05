package com.adjectus.silver.store;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreTypeRepository extends JpaRepository<StoreType, Long> {
  Optional<StoreType> findByName(String name);
}
