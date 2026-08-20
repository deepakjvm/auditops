package com.adjectus.silver.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.repository.VariableRepository;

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
