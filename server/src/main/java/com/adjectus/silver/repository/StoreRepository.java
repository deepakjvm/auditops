package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Store;

public interface StoreRepository extends JpaRepository<Store, Long> {
  List<Store> findAll();
}
