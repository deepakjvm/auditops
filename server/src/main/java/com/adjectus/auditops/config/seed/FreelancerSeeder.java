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

  private static final List<String> DEFAULT_LOCATIONS =
      List.of("Mumbai", "Delhi NCR", "Bengaluru", "Chennai", "Hyderabad", "Pune", "Kolkata", "Ahmedabad");

  public FreelancerSeeder(
      FreelancerRepository freelancerRepository, PasswordEncoder passwordEncoder) {
    this.freelancerRepo = freelancerRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<Freelancer> seed(int count) {
    return seed(count, null);
  }

  public List<Freelancer> seed(int count, List<City> cities) {
    List<Freelancer> freelancers = new ArrayList<>();

    // Primary demo freelancer auditor
    Freelancer primary = new Freelancer();
    primary.setName("Vikramaditya Roy");
    primary.setEmail("auditor.freelancer@adjectus.com");
    primary.setPassword(null);
    primary.setRole("ROLE_AUDITOR");
    primary.setPhoneNum("0987 654 3210");
    primary.setLocation("Mumbai");
    primary.setFee(1500);
    primary.setCreatedAt(java.time.LocalDateTime.now().minusDays(14));
    primary.setCreatedByName("Demo Business Head 2");
    primary.setCreatedByEmail("bh2@example.com");
    freelancers.add(primary);

    for (int i = 1; i < count; i++) {
      Freelancer fl = new Freelancer();
      fl.setName(faker.name().fullName());
      fl.setEmail("freelancer" + (i + 1) + "@adjectus.com");
      fl.setPassword(null);
      fl.setRole("ROLE_AUDITOR");
      fl.setPhoneNum(faker.phoneNumber().phoneNumber());
      fl.setFee(1000 + (i % 6) * 200);
      fl.setLocation(DEFAULT_LOCATIONS.get(i % DEFAULT_LOCATIONS.size()));
      fl.setCreatedAt(java.time.LocalDateTime.now().minusDays(i * 2L + 1));
      fl.setCreatedByName("Demo PM 1");
      fl.setCreatedByEmail("pm1@example.com");
      freelancers.add(fl);
    }

    return freelancerRepo.saveAll(freelancers);
  }
}
