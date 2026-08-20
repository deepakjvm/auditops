package com.adjectus.silver.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Vendor;

public interface VendorRepository extends JpaRepository<Vendor, Long> {
}
