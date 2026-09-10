package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Store;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreRepository extends JpaRepository<Store, Long> {
  List<Store> findAll();
}
