package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.VendorRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
public class VendorSeeder {
  private final VendorRepository vendorRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(2));

  public VendorSeeder(VendorRepository vendorRepository) {
    this.vendorRepo = vendorRepository;
  }

  public List<Vendor> seed(int count) {
    List<Vendor> vendors = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Vendor vendor = new Vendor();
      vendor.setName(faker.company().name());
      vendor.setPhoneNum(faker.phoneNumber().phoneNumber());
      vendors.add(vendor);
    }

    return vendorRepo.saveAll(vendors);
  }
}
