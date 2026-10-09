package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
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

    for (Client client : clients) {
      int random = ThreadLocalRandom.current().nextInt(1, 3);
      for (int j = 0; j < random; j++) {
        Brand brand = new Brand();
        brand.setName(faker.brand().sport());
        brand.setClient(client);
        brands.add(brand);
      }
    }

    return brandRepo.saveAll(brands);
  }
}
