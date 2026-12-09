package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

@Component
public class VendorSeeder {
  private final VendorRepository vendorRepo;
  private final StorageService storageService;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(2));

  @Autowired
  public VendorSeeder(
      VendorRepository vendorRepository,
      @Autowired(required = false) StorageService storageService) {
    this.vendorRepo = vendorRepository;
    this.storageService = storageService;
  }

  public VendorSeeder(VendorRepository vendorRepository) {
    this(vendorRepository, null);
  }

  public List<Vendor> seed(int count) {
    SeedEmployeesLoader.CreatorRef creator = SeedEmployeesLoader.load().vendorCreator();
    String docUrl =
        storageService != null
            ? storageService.getUrl("vendors/temp2.pdf")
            : "http://127.0.0.1:9000/proforma-invoices/vendors/temp2.pdf";
    List<Vendor> vendors = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Vendor vendor = new Vendor();
      vendor.setName(faker.company().name());
      vendor.setPhoneNum(faker.phoneNumber().phoneNumber());
      vendor.setAgreementUrl(docUrl);
      vendor.setCommercialUrl(docUrl);
      vendor.setCreatedAt(java.time.LocalDateTime.now().minusDays(i * 3L + 1));
      vendor.setCreatedByName(creator.name());
      vendor.setCreatedByEmail(creator.email());
      vendors.add(vendor);
    }

    return vendorRepo.saveAll(vendors);
  }
}
