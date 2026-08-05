package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.StoreService;
import com.adjectus.silver.entity.Store;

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
