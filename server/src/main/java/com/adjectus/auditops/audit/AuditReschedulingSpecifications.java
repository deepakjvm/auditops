package com.adjectus.auditops.audit;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;
import tools.jackson.databind.JsonNode;
import com.adjectus.auditops.common.util.AgGridFilterSupport;

public class AuditReschedulingSpecifications {

  public static Specification<AuditRescheduling> search(String query) {
    if (query == null || query.isBlank()) {
      return (root, cq, cb) -> cb.conjunction();
    }
    String pattern = "%" + query.trim().toLowerCase() + "%";
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.LEFT);
      var store = audit.join("store", JoinType.LEFT);
      var brand = store.join("brand", JoinType.LEFT);
      var client = brand.join("client", JoinType.LEFT);
      var city = store.join("city", JoinType.LEFT);
      var hotel = audit.join("hotel", JoinType.LEFT);
      var hotelAddress = hotel.join("address", JoinType.LEFT);
      var hotelCity = hotelAddress.join("city", JoinType.LEFT);

      return cb.or(
          cb.like(cb.lower(root.get("reason")), pattern),
          cb.like(cb.lower(root.get("rescheduledByName")), pattern),
          cb.like(cb.lower(root.get("rescheduledByEmail")), pattern),
          cb.like(cb.lower(store.get("name")), pattern),
          cb.like(cb.lower(store.get("code")), pattern),
          cb.like(cb.lower(brand.get("name")), pattern),
          cb.like(cb.lower(client.get("name")), pattern),
          cb.like(cb.lower(city.get("name")), pattern),
          cb.like(cb.lower(hotel.get("oyoName")), pattern),
          cb.like(cb.lower(hotel.get("name")), pattern),
          cb.like(cb.lower(hotel.get("code")), pattern),
          cb.like(cb.lower(hotelCity.get("name")), pattern));
    };
  }

  public static Specification<AuditRescheduling> forClient(Long clientId) {
    if (clientId == null) return null;
    return (root, cq, cb) ->
        cb.equal(
            root.join("audit")
                .join("store")
                .join("brand")
                .join("client")
                .get("id"),
            clientId);
  }

  public static Specification<AuditRescheduling> forCity(Long cityId) {
    if (cityId == null) return null;
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.LEFT);
      var storeCity = audit.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
      var hotelCity = audit.join("hotel", JoinType.LEFT)
          .join("address", JoinType.LEFT)
          .join("city", JoinType.LEFT);
      return cb.or(cb.equal(storeCity.get("id"), cityId), cb.equal(hotelCity.get("id"), cityId));
    };
  }

  public static Specification<AuditRescheduling> forBrand(Long brandId) {
    if (brandId == null) return null;
    return (root, cq, cb) ->
        cb.equal(root.join("audit").join("store").join("brand").get("id"), brandId);
  }

  public static Specification<AuditRescheduling> forAudit(Long auditId) {
    if (auditId == null) return null;
    return (root, cq, cb) -> cb.equal(root.get("audit").get("id"), auditId);
  }

  public static Specification<AuditRescheduling> forOyoAudits() {
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.INNER);
      var pmJoin = audit.join("proforma", JoinType.LEFT)
                        .join("projectManager", JoinType.LEFT);
      return cb.or(
          cb.isNotNull(audit.get("hotel")),
          cb.isTrue(pmJoin.get("isOyo")));
    };
  }

  public static Specification<AuditRescheduling> forRetailAudits() {
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.INNER);
      var pmJoin = audit.join("proforma", JoinType.LEFT)
                        .join("projectManager", JoinType.LEFT);
      return cb.and(
          cb.isNull(audit.get("hotel")),
          cb.or(
              cb.isNull(pmJoin.get("id")),
              cb.isNull(pmJoin.get("isOyo")),
              cb.isFalse(pmJoin.get("isOyo"))));
    };
  }

  public static Specification<AuditRescheduling> forProjectManagerEmail(String email) {
    if (email == null || email.isBlank()) return null;
    return (root, cq, cb) ->
        cb.equal(
            cb.lower(root.join("audit").join("proforma").join("projectManager").get("email")),
            email.trim().toLowerCase());
  }

  public static Specification<AuditRescheduling> forPendingAudits() {
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.INNER);
      return cb.and(
          cb.isNull(audit.get("completed")),
          cb.isNull(audit.get("cancelled")));
    };
  }

  public static Specification<AuditRescheduling> forScheduledDateBetween(
      com.adjectus.auditops.common.dto.DateRange dateRange) {
    if (dateRange == null) return null;
    return (root, cq, cb) -> {
      var audit = root.join("audit", JoinType.INNER);
      if (dateRange.from() != null && dateRange.to() != null) {
        return cb.between(audit.get("auditDate"), dateRange.from(), dateRange.to());
      } else if (dateRange.from() != null) {
        return cb.greaterThanOrEqualTo(audit.get("auditDate"), dateRange.from());
      } else if (dateRange.to() != null) {
        return cb.lessThanOrEqualTo(audit.get("auditDate"), dateRange.to());
      }
      return null;
    };
  }

  public static Specification<AuditRescheduling> withGridFilters(
      Map<String, JsonNode> gridFilters) {
    return AgGridFilterSupport.toSpecification(
        gridFilters,
        colId ->
            switch (colId) {
              case "auditId" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.numberPredicate(cb, root.get("audit").get("id"), cond);
              case "storeName" ->
                  (root, cq, cb, cond) -> {
                    var audit = root.join("audit", JoinType.LEFT);
                    var store = audit.join("store", JoinType.LEFT);
                    var hotel = audit.join("hotel", JoinType.LEFT);
                    Expression<String> expr =
                        cb.coalesce(
                            store.get("name"),
                            cb.coalesce(hotel.get("oyoName"), hotel.get("name")));
                    return AgGridFilterSupport.textPredicate(cb, expr, cond);
                  };
              case "storeCode" ->
                  (root, cq, cb, cond) -> {
                    var audit = root.join("audit", JoinType.LEFT);
                    Expression<String> expr =
                        cb.coalesce(
                            audit.join("store", JoinType.LEFT).get("code"),
                            audit.join("hotel", JoinType.LEFT).get("code"));
                    return AgGridFilterSupport.textPredicate(cb, expr, cond);
                  };
              case "cityName" ->
                  (root, cq, cb, cond) -> {
                    var audit = root.join("audit", JoinType.LEFT);
                    var storeCity = audit.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
                    var hotelCity =
                        audit.join("hotel", JoinType.LEFT)
                            .join("address", JoinType.LEFT)
                            .join("city", JoinType.LEFT);
                    return AgGridFilterSupport.textPredicate(
                        cb, cb.coalesce(storeCity.get("name"), hotelCity.get("name")), cond);
                  };
              case "clientName" ->
                  (root, cq, cb, cond) -> {
                    var audit = root.join("audit", JoinType.LEFT);
                    var client =
                        audit.join("store", JoinType.LEFT)
                            .join("brand", JoinType.LEFT)
                            .join("client", JoinType.LEFT);
                    Expression<String> expr =
                        cb.<String>selectCase()
                            .when(cb.isNotNull(client.get("name")), client.get("name"))
                            .when(cb.isNotNull(audit.get("hotel")), cb.literal("Oyo"))
                            .otherwise(cb.nullLiteral(String.class));
                    return AgGridFilterSupport.textPredicate(cb, expr, cond);
                  };
              case "brandName" ->
                  (root, cq, cb, cond) -> {
                    var audit = root.join("audit", JoinType.LEFT);
                    var brand = audit.join("store", JoinType.LEFT).join("brand", JoinType.LEFT);
                    Expression<String> expr =
                        cb.<String>selectCase()
                            .when(cb.isNotNull(brand.get("name")), brand.get("name"))
                            .when(cb.isNotNull(audit.get("hotel")), cb.literal("Oyo"))
                            .otherwise(cb.nullLiteral(String.class));
                    return AgGridFilterSupport.textPredicate(cb, expr, cond);
                  };
              case "previousDate" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.localDatePredicate(cb, root.get("previousDate"), cond);
              case "newDate" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.localDatePredicate(cb, root.get("newDate"), cond);
              case "reason" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.textPredicate(cb, root.get("reason"), cond);
              case "rescheduledByName" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.textPredicate(
                          cb, cb.coalesce(root.get("rescheduledByName"), cb.literal("System")), cond);
              case "rescheduledAt" ->
                  (root, cq, cb, cond) ->
                      AgGridFilterSupport.localDateTimePredicate(
                          cb, root.get("rescheduledAt"), cond);
              case "currentStatus" ->
                  (root, cq, cb, cond) -> {
                    Subquery<Audit> sub = cq.subquery(Audit.class);
                    Root<Audit> auditRoot = sub.from(Audit.class);
                    sub.select(auditRoot)
                        .where(
                            cb.equal(auditRoot.get("id"), root.get("audit").get("id")),
                            AuditSpecifications.resolveAuditStatusGridPredicate(
                                auditRoot, cq, cb, cond));
                    return cb.exists(sub);
                  };
                  default -> null;
            });
  }

  public static Specification<AuditRescheduling> withSort(String sortField, String sortDirection) {
    String field = sortField != null ? sortField.trim() : "id";
    boolean ascending = "ASC".equalsIgnoreCase(sortDirection);
    return (root, cq, cb) -> {
      Expression<?> sortExpr =
          switch (field) {
            case "id" -> root.get("id");
            case "auditId" -> root.get("audit").get("id");
            case "previousDate" -> root.get("previousDate");
            case "newDate" -> root.get("newDate");
            case "reason" -> root.get("reason");
            case "rescheduledByName" ->
                cb.coalesce(root.get("rescheduledByName"), cb.literal("System"));
            case "rescheduledAt" -> root.get("rescheduledAt");
            case "storeName" -> {
              var audit = root.join("audit", JoinType.LEFT);
              var store = audit.join("store", JoinType.LEFT);
              var hotel = audit.join("hotel", JoinType.LEFT);
              yield cb.coalesce(
                  store.get("name"), cb.coalesce(hotel.get("oyoName"), hotel.get("name")));
            }
            case "storeCode" -> {
              var audit = root.join("audit", JoinType.LEFT);
              yield cb.coalesce(
                  audit.join("store", JoinType.LEFT).get("code"),
                  audit.join("hotel", JoinType.LEFT).get("code"));
            }
            case "cityName" -> {
              var audit = root.join("audit", JoinType.LEFT);
              var storeCity = audit.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
              var hotelCity =
                  audit.join("hotel", JoinType.LEFT)
                      .join("address", JoinType.LEFT)
                      .join("city", JoinType.LEFT);
              yield cb.coalesce(storeCity.get("name"), hotelCity.get("name"));
            }
            case "clientName" -> {
              var audit = root.join("audit", JoinType.LEFT);
              var client =
                  audit.join("store", JoinType.LEFT)
                      .join("brand", JoinType.LEFT)
                      .join("client", JoinType.LEFT);
              yield cb.<String>selectCase()
                  .when(cb.isNotNull(client.get("name")), client.get("name"))
                  .when(cb.isNotNull(audit.get("hotel")), cb.literal("Oyo"))
                  .otherwise(cb.nullLiteral(String.class));
            }
            case "brandName" -> {
              var audit = root.join("audit", JoinType.LEFT);
              var brand = audit.join("store", JoinType.LEFT).join("brand", JoinType.LEFT);
              yield cb.<String>selectCase()
                  .when(cb.isNotNull(brand.get("name")), brand.get("name"))
                  .when(cb.isNotNull(audit.get("hotel")), cb.literal("Oyo"))
                  .otherwise(cb.nullLiteral(String.class));
            }
            case "currentStatus" -> {
              var audit = root.join("audit", JoinType.LEFT);
              var comp = audit.join("completed", JoinType.LEFT);
              var canc = audit.join("cancelled", JoinType.LEFT);
              yield cb.<String>selectCase()
                  .when(cb.isNotNull(canc.get("id")), cb.literal("cancelled"))
                  .when(
                      cb.and(
                          cb.equal(comp.get("status"), "APPROVED"),
                          cb.isNotNull(comp.get("approvedAt"))),
                      cb.literal("completed"))
                  .when(
                      cb.or(
                          cb.equal(comp.get("status"), "IN_REVIEW"),
                          cb.equal(comp.get("status"), "REJECTED")),
                      cb.literal("in_review"))
                  .when(cb.isNull(audit.get("auditDate")), cb.literal("unscheduled"))
                  .otherwise(cb.literal("pending"));
            }
            default -> root.get("id");
          };
      AgGridFilterSupport.applyOrderByNullsLast(root, cq, cb, sortExpr, ascending);
      return null;
    };
  }
}
