package com.adjectus.auditops.audit;

import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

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
}
