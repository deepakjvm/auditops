package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Shift;
import com.adjectus.silver.entity.StockistType;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.StoreType;
import com.adjectus.silver.repository.StoreRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
public class StoreSeeder {
  private final StoreRepository storeRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(9));

  public StoreSeeder(StoreRepository storeRepository) {
    this.storeRepo = storeRepository;
  }

  public List<Store> seed(
      int count, List<City> cities, List<Brand> brands, List<StoreType> storeTypes) {
    List<Store> stores = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Store store = new Store();
      store.setName(faker.company().name());
      store.setCode(Long.toString(faker.number().numberBetween(1L, 9999999999L + 1)));
      store.setPhoneNum(faker.phoneNumber().phoneNumber());
      store.setEmail(faker.internet().emailAddress());
      store.setStockistType(i % 2 == 0 ? StockistType.SUB_STOCKIST : StockistType.SUPER_STOCKIST);
      store.setStoreType(faker.options().nextElement(storeTypes));
      store.setAddress(faker.address().fullAddress());
      store.setShift(i % 2 != 0 ? Shift.DAY_SHIFT : Shift.NIGHT_SHIFT);
      store.setCity(faker.options().nextElement(cities));
      store.setBrand(faker.options().nextElement(brands));

      stores.add(store);
    }

    return storeRepo.saveAll(stores);
  }
}
