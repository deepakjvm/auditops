package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VendorRepository;

@Service
public class VendorService {
  private final VendorRepository repo;

  public VendorService(VendorRepository vendorRepository) {
    this.repo = vendorRepository;
  }

  public List<Vendor> getAll() {
    return repo.findAll();
  }
}
