package com.adjectus.silver.util;

import com.adjectus.silver.dto.filter.DateRange;
import com.adjectus.silver.dto.filter.NumberRange;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.ProformaInvoice;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

public class ProformaSpecifications {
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
      return cb.like(cb.lower(root.get("number")), "%" + search.toLowerCase() + "%");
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

  public static Specification<ProformaInvoice> hasStoreType(Long storeTypeId) {
    return (root, query, cb) -> {
      if (storeTypeId == null) {
        return null;
      }
      Subquery<Audit> subquery = query.subquery(Audit.class);
      Root<Audit> audit = subquery.from(Audit.class);
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.equal(audit.get("store").get("type").get("id"), storeTypeId));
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
      subquery
          .select(audit)
          .where(
              cb.equal(audit.get("proforma"), root),
              cb.equal(audit.get("store").get("city").get("id"), cityId));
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
