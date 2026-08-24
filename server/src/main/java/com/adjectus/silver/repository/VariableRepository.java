package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Variable;

public interface VariableRepository extends JpaRepository<Variable, Long> {
  List<Variable> findAll();
  List<Variable> findAllByVendorId(Long vendorId);
  List<Variable> findAllByIdIn(List<Long> variableIds);
}
