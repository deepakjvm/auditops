package com.adjectus.silver.service;

import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.VariableRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class VariableService {
  private final VariableRepository repo;

  public VariableService(VariableRepository variableRepository) {
    this.repo = variableRepository;
  }

  public List<Variable> getAll() {
    return repo.findAll();
  }
}
