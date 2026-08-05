package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.VendorEmpService;
import com.adjectus.silver.entity.VendorEmployee;

@RestController
public class VendorEmpController {
  private final VendorEmpService svc;

  public VendorEmpController(VendorEmpService vendorEmpService) {
    this.svc = vendorEmpService;
  }

  @GetMapping("/api/vendorEmployees")
  public List<VendorEmployee> getAll() {
    return svc.getAll();
  }
}
