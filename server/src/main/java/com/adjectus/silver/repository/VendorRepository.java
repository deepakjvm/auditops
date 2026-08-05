package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Vendor;

@RestController
public interface VendorRepository extends CrudRepository<Vendor, Long> {
  List<Vendor> findAll();
}
