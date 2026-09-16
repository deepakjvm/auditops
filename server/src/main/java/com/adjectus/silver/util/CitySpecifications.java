package com.adjectus.silver.util;

import com.adjectus.silver.entity.City;
import org.springframework.data.jpa.domain.Specification;

public class CitySpecifications {
  public static Specification<City> search(String q) {
    return (root, query, cb) -> {
      if (q == null || q.isBlank()) {
        return null;
      }
      String pattern = "%" + q.toLowerCase().trim() + "%";
      return cb.or(
          cb.like(cb.lower(root.get("name")), pattern),
          cb.like(cb.lower(root.get("state")), pattern));
    };
  }

  public static Specification<City> hasZone(String zone) {
    return (root, query, cb) -> {
      if (zone == null || zone.isBlank()) {
        return null;
      }
      return cb.equal(cb.lower(root.get("zone")), zone.toLowerCase().trim());
    };
  }

  public static Specification<City> hasIsMetro(Boolean isMetro) {
    return (root, query, cb) -> {
      if (isMetro == null) {
        return null;
      }
      return cb.equal(root.get("isMetro"), isMetro);
    };
  }
}
