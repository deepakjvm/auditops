package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.VendorEmployee;

@RestController
public interface VendorEmpRepository extends CrudRepository<VendorEmployee, Long> {
  List<VendorEmployee> findAll();
}
