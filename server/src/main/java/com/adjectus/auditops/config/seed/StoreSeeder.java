package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StockistType;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreType;

@Component
public class StoreSeeder {
  private final StoreRepository storeRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(9));

  public StoreSeeder(StoreRepository storeRepository) {
    this.storeRepo = storeRepository;
  }

  public List<Store> seed(
      int count, List<City> cities, List<Brand> brands) {
    List<Store> stores = new ArrayList<>();
    City delhi =
        cities.stream()
            .filter(c -> "Delhi".equalsIgnoreCase(c.getName()))
            .findFirst()
            .orElse(cities.get(0));
    City gurgaon =
        cities.stream()
            .filter(c -> "Gurgaon".equalsIgnoreCase(c.getName()))
            .findFirst()
            .orElse(delhi);
    Brand puma =
        brands.stream()
            .filter(b -> "Puma".equalsIgnoreCase(b.getName()))
            .findFirst()
            .orElse(brands.get(0));
    Brand nike =
        brands.stream()
            .filter(b -> "Nike".equalsIgnoreCase(b.getName()))
            .findFirst()
            .orElse(brands.get(0));
    Brand adidas =
        brands.stream()
            .filter(b -> "Adidas".equalsIgnoreCase(b.getName()))
            .findFirst()
            .orElse(brands.get(0));
    StoreType defaultStoreType = StoreType.STORE;

    Store s1 = new Store();
    s1.setName("Puma Flagship Store - Connaught Place");
    s1.setCode("DEL-PUM-101");
    s1.setPhoneNum("+91 11 4151 7890");
    s1.setEmail("cp.store@puma.com");
    s1.setStockistType(StockistType.SUPER_STOCKIST);
    s1.setStoreType(defaultStoreType);
    s1.setAddress("F-Block, Inner Circle, Connaught Place, New Delhi");
    s1.setShift(Shift.DAY_SHIFT);
    s1.setCity(delhi);
    s1.setBrand(puma);
    stores.add(s1);

    Store s2 = new Store();
    s2.setName("Nike - Select Citywalk Mall");
    s2.setCode("DEL-NIK-102");
    s2.setPhoneNum("+91 11 4056 2301");
    s2.setEmail("saket.store@nike.com");
    s2.setStockistType(StockistType.SUPER_STOCKIST);
    s2.setStoreType(defaultStoreType);
    s2.setAddress("Unit G-14, Ground Floor, Select Citywalk Mall, Saket, New Delhi");
    s2.setShift(Shift.DAY_SHIFT);
    s2.setCity(delhi);
    s2.setBrand(nike);
    stores.add(s2);

    Store s3 = new Store();
    s3.setName("Adidas Originals - DLF CyberHub");
    s3.setCode("GGN-ADI-103");
    s3.setPhoneNum("+91 124 456 7812");
    s3.setEmail("cyberhub.store@adidas.com");
    s3.setStockistType(StockistType.SUPER_STOCKIST);
    s3.setStoreType(defaultStoreType);
    s3.setAddress("Shop 4B, Ground Floor, DLF CyberHub, DLF Phase 2, Gurugram");
    s3.setShift(Shift.DAY_SHIFT);
    s3.setCity(gurgaon);
    s3.setBrand(adidas);
    stores.add(s3);

    StoreType[] storeTypeValues = StoreType.values();
    for (int i = 3; i < count; i++) {
      Store store = new Store();
      store.setName(faker.company().name());
      store.setCode(Long.toString(faker.number().numberBetween(1L, 9999999999L + 1)));
      store.setPhoneNum(faker.phoneNumber().phoneNumber());
      store.setEmail(faker.internet().emailAddress());
      store.setStockistType(i % 2 == 0 ? StockistType.SUB_STOCKIST : StockistType.SUPER_STOCKIST);
      store.setStoreType(storeTypeValues[i % storeTypeValues.length]);
      store.setAddress(faker.address().fullAddress());
      store.setShift(i % 2 != 0 ? Shift.DAY_SHIFT : Shift.NIGHT_SHIFT);
      store.setCity(faker.options().nextElement(cities));
      store.setBrand(faker.options().nextElement(brands));

      stores.add(store);
    }

    return storeRepo.saveAll(stores);
  }
}
