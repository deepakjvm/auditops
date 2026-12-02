package com.adjectus.auditops.store;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class StoreService {
  private final StoreRepository repo;

  public StoreService(StoreRepository storeRepository) {
    this.repo = storeRepository;
  }

  public List<Store> getAll() {
    return repo.findAll();
  }

  /**
   * Parses a user-supplied store type string (case-insensitive) into a StoreType enum.
   * Accepts Store, Distributor (or DB), and Warehouse (or WH).
   */
  public static StoreType parseStoreType(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "store" -> StoreType.STORE;
      case "distributor", "db" -> StoreType.DISTRIBUTOR;
      case "warehouse", "wh" -> StoreType.WAREHOUSE;
      default -> null;
    };
  }

  /**
   * Returns true when raw input uses an abbreviation alias (DB or WH) rather than the full name.
   */
  public static boolean isStoreTypeAlias(String raw) {
    if (raw == null || raw.isBlank()) {
      return false;
    }
    String norm = raw.trim().toLowerCase(Locale.ROOT);
    return "db".equals(norm) || "wh".equals(norm);
  }

  public static String formatStoreType(StoreType type) {
    if (type == null) {
      return null;
    }
    return switch (type) {
      case STORE -> "Store";
      case DISTRIBUTOR -> "Distributor";
      case WAREHOUSE -> "Warehouse";
    };
  }
}
