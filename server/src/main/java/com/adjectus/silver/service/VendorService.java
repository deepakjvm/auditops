package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VendorRepository;

@Service
public class VendorService {
  private final VendorRepository repo;

  public VendorService(VendorRepository vendorRepository) {
    this.repo = vendorRepository;
  }

  public Page<Vendor> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }
  
  public Optional<Vendor> getOne(long id) {
    return repo.findById(id);
  }

  public Vendor create(Vendor vendor) {
    return repo.save(vendor);
  }

  public Vendor update(Vendor vendor) {
    return repo.save(vendor);
  }

  public void delete(Vendor vendor) {
    repo.delete(vendor);
  }
}
