package com.adjectus.auditops.vendor;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface VariableRepository
    extends JpaRepository<Variable, Long>, JpaSpecificationExecutor<Variable> {
  List<Variable> findAll();

  @org.springframework.data.jpa.repository.Query(
      "SELECT v FROM Variable v WHERE v.vendor.id = :vendorId")
  List<Variable> findByVendorId(
      @org.springframework.data.repository.query.Param("vendorId") Long vendorId);

  @org.springframework.data.jpa.repository.Query(
      "SELECT v FROM Variable v WHERE v.vendor.id = :vendorId")
  Page<Variable> findByVendorId(
      @org.springframework.data.repository.query.Param("vendorId") Long vendorId,
      Pageable pageable);

  @org.springframework.data.jpa.repository.Query(
      "SELECT v FROM Variable v WHERE v.vendor.id IN :vendorIds")
  List<Variable> findByVendorIdIn(
      @org.springframework.data.repository.query.Param("vendorIds") List<Long> vendorIds);

  List<Variable> findByIdIn(List<Long> variableIds);

  Optional<Variable> findByEmailIgnoreCase(String email);

  Page<Variable> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
