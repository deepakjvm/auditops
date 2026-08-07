package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.VendorEmployee;
import com.adjectus.silver.repository.VendorEmpRepository;

@Service
public class VendorEmpService {
  private final VendorEmpRepository repo;

  public VendorEmpService(VendorEmpRepository vendorEmpRepository) {
    this.repo = vendorEmpRepository;
  }

  public List<VendorEmployee> getAll() {
    return repo.findAll();
  }
}
