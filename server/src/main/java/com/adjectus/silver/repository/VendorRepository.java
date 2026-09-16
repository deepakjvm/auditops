package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Vendor;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface VendorRepository
    extends JpaRepository<Vendor, Long>, JpaSpecificationExecutor<Vendor> {
  List<Vendor> findByIdIn(List<Long> ids);

  Page<Vendor> findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCase(
      String name, String phoneNum, Pageable pageable);
}
