package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VariableRepository;

import net.datafaker.Faker;

@Component
public class VariableSeeder {
  private final VariableRepository variableRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(2));

  public VariableSeeder(VariableRepository variableRepository) {
    this.variableRepo = variableRepository;
  }

  public List<Variable> seed(List<Vendor> vendors, int variablesPerVendor) {
    List<Variable> variables = new ArrayList<>();

    for (int i = 0; i < vendors.size(); i++) {
      for (int j = 0; j < variablesPerVendor; j++) {
        Variable variable = new Variable();

        variable.setVendor(vendors.get(i));
        variable.setName(faker.name().fullName());
        variable.setPhoneNum(faker.phoneNumber().phoneNumber());

        variables.add(variable);
      }
    }

    return variableRepo.saveAll(variables);
  }
}
