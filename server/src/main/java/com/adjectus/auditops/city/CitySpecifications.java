package com.adjectus.auditops.city;

import java.util.Map;
import org.springframework.data.jpa.domain.Specification;
import tools.jackson.databind.JsonNode;
import com.adjectus.auditops.common.util.AgGridFilterSupport;

public class CitySpecifications {
  public static Specification<City> search(String q) {
    return (root, query, cb) -> {
      if (q == null || q.isBlank()) {
        return null;
      }
      String pattern = "%" + q.toLowerCase().trim() + "%";
      String canonical = CityFuzzySearchService.resolveHistoricalName(q);
      if (canonical != null && !canonical.equalsIgnoreCase(q.trim())) {
        String canonicalPattern = "%" + canonical.toLowerCase().trim() + "%";
        return cb.or(
            cb.like(cb.lower(root.get("name")), pattern),
            cb.like(cb.lower(root.get("name")), canonicalPattern),
            cb.like(cb.lower(root.get("state")), pattern));
      }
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

  public static Specification<City> withGridFilters(Map<String, JsonNode> gridFilters) {
    return AgGridFilterSupport.toSpecification(
        gridFilters,
        colId ->
            switch (colId) {
              case "name" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.textPredicate(cb, root.get("name"), cond);
              case "state" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.textPredicate(cb, root.get("state"), cond);
              case "zone" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.textPredicate(cb, root.get("zone"), cond);
              case "isMetro" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.booleanLabelPredicate(
                          cb, root.get("isMetro"), cond, "Metro", "Non-Metro");
              default -> null;
            });
  }
}
