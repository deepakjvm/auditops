package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Store;

@RestController
public interface StoreRepository extends CrudRepository<Store, Long> {
  List<Store> findAll();
}
