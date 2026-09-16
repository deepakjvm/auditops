package com.adjectus.silver.service;

import com.adjectus.silver.dto.response.VendorWorkload;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.VendorRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class VendorService {
  private final VendorRepository repo;
  private final AssignedVarRepository assignedVarRepo;

  public VendorService(
      VendorRepository vendorRepository, AssignedVarRepository assignedVarRepository) {
    this.repo = vendorRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public Page<Vendor> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<Vendor> getAllWithFilter(String q, Pageable pageable) {
    if (q == null || q.isBlank()) {
      return repo.findAll(pageable);
    }
    String search = q.trim();
    return repo.findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCase(
        search, search, pageable);
  }

  public Optional<Vendor> getOne(long id) {
    return repo.findById(id);
  }

  public List<Vendor> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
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

  public List<VendorWorkload> getVendorWorkload() {
    return assignedVarRepo.getVendorWorkload(PageRequest.of(0, 20));
  }
}
