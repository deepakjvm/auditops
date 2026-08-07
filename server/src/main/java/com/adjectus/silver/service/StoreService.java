package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Store;
import com.adjectus.silver.repository.StoreRepository;

@Service
public class StoreService {
  private final StoreRepository repo;

  public StoreService(StoreRepository storeRepository) {
    this.repo = storeRepository;
  }

  public List<Store> getAll() {
    return repo.findAll();
  }
}
