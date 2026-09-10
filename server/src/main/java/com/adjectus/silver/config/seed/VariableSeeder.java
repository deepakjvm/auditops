package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VariableRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
public class VariableSeeder {
  private final VariableRepository variableRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(3));

  public VariableSeeder(VariableRepository variableRepository) {
    this.variableRepo = variableRepository;
  }

  public List<Variable> seed(List<Vendor> vendors) {
    List<Variable> variables = new ArrayList<>();
    for (int i = 0; i < vendors.size(); i++) {
      int random = ThreadLocalRandom.current().nextInt(7, 15 + 1);
      for (int j = 0; j < random; j++) {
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
