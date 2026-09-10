package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Variable;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariableRepository extends JpaRepository<Variable, Long> {
  List<Variable> findAll();

  List<Variable> findByVendorId(Long vendorId);

  List<Variable> findByIdIn(List<Long> variableIds);
}
