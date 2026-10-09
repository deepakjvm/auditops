package com.adjectus.auditops.store;

import java.util.List;
import org.springframework.stereotype.Service;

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
