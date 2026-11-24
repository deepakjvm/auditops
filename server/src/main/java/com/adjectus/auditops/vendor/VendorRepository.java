package com.adjectus.auditops.vendor;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface VendorRepository extends JpaRepository<Vendor, Long>, JpaSpecificationExecutor<Vendor> {
  Optional<Vendor> findByNameIgnoreCase(String name);
  Optional<Vendor> findFirstByNameIgnoreCase(String name);
  List<Vendor> findByIdIn(List<Long> ids);
  Page<Vendor> findByNameContainingIgnoreCase(String name, Pageable pageable);
  Page<Vendor> findByNameContainingIgnoreCaseOrPhoneNumContaining(
      String name, String phoneNum, Pageable pageable);
}
