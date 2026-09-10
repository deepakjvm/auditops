package com.adjectus.silver.controller;

import com.adjectus.silver.entity.Store;
import com.adjectus.silver.service.StoreService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StoreController {
  private final StoreService svc;

  public StoreController(StoreService storeService) {
    this.svc = storeService;
  }

  @GetMapping("/api/stores")
  public List<Store> getAll() {
    return svc.getAll();
  }
}
