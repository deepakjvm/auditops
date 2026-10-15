package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.datafaker.Faker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;

@Component
public class VariableSeeder {
  private final VariableRepository variableRepo;
  private final PasswordEncoder passwordEncoder;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(3));

  public VariableSeeder(VariableRepository variableRepository, PasswordEncoder passwordEncoder) {
    this.variableRepo = variableRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<Variable> seed(List<Vendor> vendors) {
    List<Variable> variables = new ArrayList<>();
    int globalCount = 0;

    for (int i = 0; i < vendors.size(); i++) {
      int random = ThreadLocalRandom.current().nextInt(7, 15 + 1);
      for (int j = 0; j < random; j++) {
        globalCount++;
        Variable variable = new Variable();
        variable.setVendor(vendors.get(i));
        variable.setPassword(null);
        variable.setRole("ROLE_AUDITOR");

        if (globalCount == 1) {
          variable.setName("Keerti Naik");
          variable.setEmail("auditor.var@adjectus.com");
          variable.setPhoneNum("0132 691 5274");
          variable.setLocation("Bengaluru");
        } else {
          variable.setName(faker.name().fullName());
          variable.setEmail("var" + globalCount + "@vendor.com");
          variable.setPhoneNum(faker.phoneNumber().phoneNumber());
          variable.setLocation(faker.address().city());
        }
        variables.add(variable);
      }
    }
    return variableRepo.saveAll(variables);
  }
}
