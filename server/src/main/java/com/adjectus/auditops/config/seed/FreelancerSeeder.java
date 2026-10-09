package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;

@Component
public class FreelancerSeeder {
  private final FreelancerRepository freelancerRepo;
  private final PasswordEncoder passwordEncoder;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(7));

  public FreelancerSeeder(
      FreelancerRepository freelancerRepository, PasswordEncoder passwordEncoder) {
    this.freelancerRepo = freelancerRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<Freelancer> seed(int count, List<City> cities) {
    List<Freelancer> freelancers = new ArrayList<>();
    String defaultPassword = passwordEncoder.encode("password");

    // Primary demo freelancer auditor
    Freelancer primary = new Freelancer();
    primary.setName("Vikramaditya Roy");
    primary.setEmail("auditor.freelancer@adjectus.com");
    primary.setPassword(defaultPassword);
    primary.setRole("ROLE_AUDITOR");
    primary.setPhoneNum("0987 654 3210");
    if (cities != null && !cities.isEmpty()) {
      primary.setCity(cities.get(0));
    }
    freelancers.add(primary);

    for (int i = 1; i < count; i++) {
      Freelancer fl = new Freelancer();
      fl.setName(faker.name().fullName());
      fl.setEmail("freelancer" + (i + 1) + "@adjectus.com");
      fl.setPassword(defaultPassword);
      fl.setRole("ROLE_AUDITOR");
      fl.setPhoneNum(faker.phoneNumber().phoneNumber());
      if (cities != null && !cities.isEmpty()) {
        fl.setCity(cities.get(i % cities.size()));
      }
      freelancers.add(fl);
    }

    return freelancerRepo.saveAll(freelancers);
  }
}
