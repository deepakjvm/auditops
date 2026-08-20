package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Variable;

@RestController
public interface VariableRepository extends CrudRepository<Variable, Long> {
  List<Variable> findAll();
  List<Variable> findAllByVendorId(Long vendorId);
  List<Variable> findAllByIdIn(List<Long> variableIds);
}
