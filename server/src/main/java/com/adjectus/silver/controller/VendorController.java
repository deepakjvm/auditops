package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.VendorService;
import com.adjectus.silver.service.VendorEmpService;
import com.adjectus.silver.entity.Vendor;

@RestController
public class VendorController {
  private final VendorService svc;

  public VendorController(VendorService vendorService) {
    this.svc = vendorService;
  }

  @GetMapping("/api/vendors")
  public List<Vendor> getAll() {
    return svc.getAll();
  }
}
