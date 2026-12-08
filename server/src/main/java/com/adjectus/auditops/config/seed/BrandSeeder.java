package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.client.Client;

@Component
public class BrandSeeder {
  private final BrandRepository brandRepo;
  private final Faker faker = new Faker(new Random(8));

  public BrandSeeder(BrandRepository brandRepository) {
    this.brandRepo = brandRepository;
  }

  public List<Brand> seed(List<Client> clients) {
    List<Brand> brands = new ArrayList<>();
    Random random = new Random(42);
    Map<Long, Set<String>> usedNamesByScope = new HashMap<>();

    for (Client client : clients) {
      int count = random.nextInt(2) + 1;
      Long scopeKey =
          client.getCreatedByPm() != null && client.getCreatedByPm().getId() != null
              ? client.getCreatedByPm().getId()
              : (client.getId() != null ? -client.getId() : 0L);
      Set<String> usedNames = usedNamesByScope.computeIfAbsent(scopeKey, k -> new HashSet<>());
      for (int j = 0; j < count; j++) {
        String name = faker.brand().sport();
        while (usedNames.contains(name.toLowerCase())) {
          name = faker.brand().sport() + " " + faker.company().buzzword();
        }
        usedNames.add(name.toLowerCase());
        Brand brand = new Brand();
        brand.setName(name);
        brand.setClient(client);
        brands.add(brand);
      }
    }

    return brandRepo.saveAll(brands);
  }
}
