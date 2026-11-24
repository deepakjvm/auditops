package com.adjectus.auditops.store;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreTypeRepository extends JpaRepository<StoreType, Long> {
  Optional<StoreType> findByName(String name);

  Optional<StoreType> findByNameIgnoreCase(String name);

  Optional<StoreType> findFirstByNameIgnoreCase(String name);
}
