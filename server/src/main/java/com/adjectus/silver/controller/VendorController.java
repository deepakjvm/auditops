package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import com.adjectus.silver.service.VendorService;
import com.adjectus.silver.entity.Vendor;

@RestController
public class VendorController {
  private final VendorService svc;

  public VendorController(VendorService vendorService) {
    this.svc = vendorService;
  }

  @GetMapping("/api/vendors")
  public ResponseEntity<List<Vendor>> getAll() {
    List<Vendor> vendors = svc.getAll();

    HttpHeaders headers = new org.springframework.http.HttpHeaders();
    headers.add(
      "Content-Range",
      "vendors " + "1" + "-" +
          vendors.size() +
          "/" + vendors.size());

    return ResponseEntity.ok().headers(headers).body(vendors);
  }
}
