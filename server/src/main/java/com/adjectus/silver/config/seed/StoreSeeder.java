package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Store;
import com.adjectus.silver.repository.StoreRepository;

import net.datafaker.Faker;

@Component
public class StoreSeeder {
  private final StoreRepository storeRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(0));

  public StoreSeeder(StoreRepository storeRepository) {
    this.storeRepo = storeRepository;
  }

  public List<Store> seed(int count) {
    List<Store> stores = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Store store = new Store();
      store.setName(faker.company().name());
      store.setPhoneNum(faker.phoneNumber().phoneNumber());
      store.setEmail(faker.internet().emailAddress());
      store.setStockistType(i % 2 == 0 ? "Sub stockist" : "Super stockist");
      store.setAddress(faker.address().fullAddress());

      stores.add(store);
    }

    return storeRepo.saveAll(stores);
  }
}
