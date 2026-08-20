package com.adjectus.silver.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.service.VariableService;
import com.adjectus.silver.entity.Variable;

@RestController
public class VariableController {
  private final VariableService svc;

  public VariableController(VariableService variableService) {
    this.svc = variableService;
  }

  @GetMapping("/api/variables")
  public List<Variable> getAll() {
    return svc.getAll();
  }
}
