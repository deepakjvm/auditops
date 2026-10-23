package com.adjectus.auditops.config.seed;

import java.util.List;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.store.StoreTypeRepository;

@Component
public class StoreTypeSeeder {
  private final StoreTypeRepository storeTypeRepo;

  public StoreTypeSeeder(StoreTypeRepository storeTypeRepository) {
    this.storeTypeRepo = storeTypeRepository;
  }

  public List<StoreType> seed() {
    List<StoreType> storeTypes =
        List.of(
            new StoreType(null, "Inventory physical"),
            new StoreType(null, "Fixed asset physical verification"),
            new StoreType(null, "Store scanning"),
            new StoreType(null, "Warehouse scanning"),
            new StoreType(null, "Distributor"),
            new StoreType(null, "Dark store"),
            new StoreType(null, "Super stock"),
            new StoreType(null, "Fixed asset physical tag"),
            new StoreType(null, "Mart"),
            new StoreType(null, "Oyo"));

    return storeTypeRepo.saveAll(storeTypes);
  }
}
