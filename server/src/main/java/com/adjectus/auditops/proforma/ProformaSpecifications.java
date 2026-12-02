package com.adjectus.auditops.proforma;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.dto.NumberRange;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.StoreService;
import com.adjectus.auditops.store.StoreType;

public class ProformaSpecifications {
  public static Specification<ProformaInvoice> forProjectManager(String pmEmail) {
    return (root, query, cb) -> {
      if (pmEmail == null || pmEmail.isBlank()) {
        return null;
      }
      return cb.equal(
          cb.lower(root.get("projectManager").get("email")),
          pmEmail.toLowerCase().trim());
    };
  }

  public static Specification<ProformaInvoice> scopeToCurrentUser() {
    if (SecurityUtils.isCurrentUserOyoPm()) {
      return (root, query, cb) -> {
        Subquery<Audit> subquery = query.subquery(Audit.class);
        Root<Audit> audit = subquery.from(Audit.class);
        subquery
            .select(audit)
            .where(
                cb.equal(audit.get("proforma"), root),
                cb.isNotNull(audit.get("hotel")));
        return cb.or(
            cb.isTrue(root.get("projectManager").get("isOyo")),
            cb.exists(subquery));
      };
    }
    if (SecurityUtils.isCurrentUserPm()) {
      return SecurityUtils.getCurrentUserEmail()
          .map(ProformaSpecifications::forProjectManager)
          .orElse((root, query, cb) -> cb.disjunction());
    }
    return (root, query, cb) -> null;
  }
  public static Specification<ProformaInvoice> hasClientId(Long clientId) {
    return (root, query, cb) -> {
      if (clientId == null) {
        return null;
      }
      Subquery<Audit> subquery = query.subquery(Audit.class);
      Root<Audit> audit = subquery.from(Audit.class);
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.equal(audit.get("store").get("brand").get("client").get("id"), clientId));
      return cb.exists(subquery);
    };
  }

  public static Specification<ProformaInvoice> hasNumberLike(String search) {
    return (root, query, cb) -> {
      if (search == null) {
        return null;
      }
      String clean = search.trim();
      if (clean.isEmpty()) {
        return null;
      }
      String normalized = clean.toUpperCase().replaceAll("[^A-Z0-9]", "");
      if (!normalized.isEmpty() && !normalized.equalsIgnoreCase(clean)) {
        return cb.or(
            cb.like(cb.lower(root.get("number")), "%" + clean.toLowerCase() + "%"),
            cb.like(cb.lower(root.get("number")), "%" + normalized.toLowerCase() + "%"));
      }
      return cb.like(cb.lower(root.get("number")), "%" + clean.toLowerCase() + "%");
    };
  }

  public static Specification<ProformaInvoice> hasPiAmtBetween(NumberRange amtRange) {
    return (root, query, cb) -> {
      if (amtRange == null) {
        return null;
      }
      return cb.between(root.get("amount"), amtRange.from(), amtRange.to());
    };
  }

  public static Specification<ProformaInvoice> hasBrandId(Long brandId) {
    return (root, query, cb) -> {
      if (brandId == null) {
        return null;
      }
      Subquery<Audit> subquery = query.subquery(Audit.class);
      Root<Audit> audit = subquery.from(Audit.class);
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.equal(audit.get("store").get("brand").get("id"), brandId));
      return cb.exists(subquery);
    };
  }

  public static Specification<ProformaInvoice> hasStoreType(String storeType) {
    return (root, query, cb) -> {
      if (storeType == null || storeType.isBlank()) {
        return null;
      }
      StoreType parsed = StoreService.parseStoreType(storeType);
      if (parsed == null) {
        return cb.disjunction();
      }
      Subquery<Audit> subquery = query.subquery(Audit.class);
      Root<Audit> audit = subquery.from(Audit.class);
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.equal(audit.get("store").get("storeType"), parsed));
      return cb.exists(subquery);
    };
  }

  public static Specification<ProformaInvoice> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      Subquery<Audit> subquery = query.subquery(Audit.class);
      Root<Audit> audit = subquery.from(Audit.class);
      var storeCity = audit.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
      var hotelCity = audit.join("hotel", JoinType.LEFT)
          .join("address", JoinType.LEFT)
          .join("city", JoinType.LEFT);
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.or(cb.equal(storeCity.get("id"), cityId), cb.equal(hotelCity.get("id"), cityId)));
      return cb.exists(subquery);
    };
  }

  public static Specification<ProformaInvoice> hasCreationDateBetween(DateRange dateRange) {
    return (root, query, cb) -> {
      if (dateRange == null) {
        return null;
      }
      return cb.between(root.get("creationDate"), dateRange.from(), dateRange.to());
    };
  }
}
