package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Variable;

public interface AssignedVarRepository extends JpaRepository<AssignedVariable, Long> {
  // get free variables to assign auditors
  List<AssignedVariable> findAllByVariableInAndAuditCompletedIsNull(List<Variable> variables);
  // for seeder
  List<AssignedVariable> findAllByAuditIdIn(List<Long> id);
}
