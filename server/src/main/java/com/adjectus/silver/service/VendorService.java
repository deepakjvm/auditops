package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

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
  
  public Optional<Vendor> findById(long id) {
    return repo.findById(id);
  }
}
