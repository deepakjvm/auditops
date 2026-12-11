package com.adjectus.auditops.proforma;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;
import tools.jackson.databind.JsonNode;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.dto.NumberRange;
import com.adjectus.auditops.common.util.AgGridFilterSupport;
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

  public static Specification<ProformaInvoice> hasQuickFilter(String quickFilter) {
    if (quickFilter == null || quickFilter.isBlank() || "all".equalsIgnoreCase(quickFilter.trim())) {
      return (root, query, cb) -> null;
    }
    String normalized = quickFilter.trim().toLowerCase();
    if ("today".equals(normalized)) {
      return (root, query, cb) -> cb.equal(root.get("creationDate"), LocalDate.now());
    }
    if ("completed".equals(normalized)) {
      return (root, query, cb) -> {
        Subquery<Audit> hasAnyAudit = query.subquery(Audit.class);
        Root<Audit> anyA = hasAnyAudit.from(Audit.class);
        hasAnyAudit.select(anyA).where(cb.equal(anyA.get("proforma"), root));

        Subquery<Audit> hasIncompleteAudit = query.subquery(Audit.class);
        Root<Audit> incA = hasIncompleteAudit.from(Audit.class);
        var compJoin = incA.join("completed", JoinType.LEFT);
        hasIncompleteAudit
            .select(incA)
            .where(
                cb.equal(incA.get("proforma"), root),
                cb.or(
                    cb.isNull(compJoin.get("id")),
                    cb.notEqual(compJoin.get("status"), "APPROVED"),
                    cb.isNull(compJoin.get("approvedAt"))));

        return cb.and(cb.exists(hasAnyAudit), cb.not(cb.exists(hasIncompleteAudit)));
      };
    }
    return (root, query, cb) -> null;
  }

  public static Specification<ProformaInvoice> withGridFilters(Map<String, JsonNode> gridFilters) {
    return AgGridFilterSupport.toSpecification(
        gridFilters,
        colId ->
            switch (colId) {
              case "proformaNum", "number" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.textPredicate(cb, root.get("number"), cond);
              case "proformaAmt", "amount" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.numberPredicate(cb, root.get("amount"), cond);
              case "proformaGst", "gst" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.numberPredicate(cb, root.get("gst"), cond);
              case "totalAmount" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.numberPredicate(
                          cb,
                          cb.sum(cb.coalesce(root.get("amount"), 0), cb.coalesce(root.get("gst"), 0)),
                          cond);
              case "creationDate" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.localDatePredicate(cb, root.get("creationDate"), cond);
              case "clientName" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.collectionTextSubqueryPredicate(
                          root,
                          query,
                          cb,
                          cond,
                          (r, q, builder, matcher) -> {
                            Subquery<Audit> sub = q.subquery(Audit.class);
                            Root<Audit> a = sub.from(Audit.class);
                            var client =
                                a.join("store", JoinType.LEFT)
                                    .join("brand", JoinType.LEFT)
                                    .join("client", JoinType.LEFT);
                            Expression<String> expr =
                                builder
                                    .<String>selectCase()
                                    .when(builder.isNotNull(client.get("name")), client.get("name"))
                                    .when(builder.isNotNull(a.get("hotel")), builder.literal("Oyo"))
                                    .otherwise(builder.nullLiteral(String.class));
                            return sub.select(a)
                                .where(builder.equal(a.get("proforma"), r), matcher.apply(expr));
                          });
              case "brands" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.collectionTextSubqueryPredicate(
                          root,
                          query,
                          cb,
                          cond,
                          (r, q, builder, matcher) -> {
                            Subquery<Audit> sub = q.subquery(Audit.class);
                            Root<Audit> a = sub.from(Audit.class);
                            var brand = a.join("store", JoinType.LEFT).join("brand", JoinType.LEFT);
                            Expression<String> expr =
                                builder
                                    .<String>selectCase()
                                    .when(builder.isNotNull(brand.get("name")), brand.get("name"))
                                    .when(builder.isNotNull(a.get("hotel")), builder.literal("Oyo"))
                                    .otherwise(builder.nullLiteral(String.class));
                            return sub.select(a)
                                .where(builder.equal(a.get("proforma"), r), matcher.apply(expr));
                          });
              case "auditTypes" ->
                  (root, query, cb, cond) ->
                      AgGridFilterSupport.collectionTextSubqueryPredicate(
                          root,
                          query,
                          cb,
                          cond,
                          (r, q, builder, matcher) -> {
                            Subquery<Audit> sub = q.subquery(Audit.class);
                            Root<Audit> a = sub.from(Audit.class);
                            var storeJoin = a.join("store", JoinType.LEFT);
                            Expression<String> expr =
                                builder
                                    .<String>selectCase()
                                    .when(
                                        builder.equal(storeJoin.get("storeType"), StoreType.STORE),
                                        builder.literal("Store"))
                                    .when(
                                        builder.equal(
                                            storeJoin.get("storeType"), StoreType.DISTRIBUTOR),
                                        builder.literal("Distributor"))
                                    .when(
                                        builder.equal(storeJoin.get("storeType"), StoreType.WAREHOUSE),
                                        builder.literal("Warehouse"))
                                    .otherwise(builder.nullLiteral(String.class));
                            return sub.select(a)
                                .where(builder.equal(a.get("proforma"), r), matcher.apply(expr));
                          });
              case "auditsCnt" ->
                  (root, query, cb, cond) -> {
                    Subquery<Long> sub = query.subquery(Long.class);
                    Root<Audit> a = sub.from(Audit.class);
                    sub.select(cb.count(a)).where(cb.equal(a.get("proforma"), root));
                    return AgGridFilterSupport.longNumberPredicate(cb, sub, cond);
                  };
              default -> null;
            });
  }

  public static Specification<ProformaInvoice> withSort(String sortField, String sortDirection) {
    String field = sortField != null ? sortField.trim() : "id";
    boolean ascending = "ASC".equalsIgnoreCase(sortDirection);
    return (root, query, cb) -> {
      Expression<?> sortExpr =
          switch (field) {
            case "id" -> root.get("id");
            case "proformaNum", "number" -> root.get("number");
            case "proformaAmt", "amount" -> root.get("amount");
            case "proformaGst", "gst" -> root.get("gst");
            case "creationDate" -> root.get("creationDate");
            case "totalAmount" ->
                cb.sum(cb.coalesce(root.get("amount"), 0), cb.coalesce(root.get("gst"), 0));
            case "clientName" -> {
              Subquery<String> sub = query.subquery(String.class);
              Root<Audit> a = sub.from(Audit.class);
              var client =
                  a.join("store", JoinType.LEFT)
                      .join("brand", JoinType.LEFT)
                      .join("client", JoinType.LEFT);
              Expression<String> expr =
                  cb.<String>selectCase()
                      .when(cb.isNotNull(client.get("name")), client.get("name"))
                      .when(cb.isNotNull(a.get("hotel")), cb.literal("Oyo"))
                      .otherwise(cb.nullLiteral(String.class));
              yield sub.select(cb.least(expr)).where(cb.equal(a.get("proforma"), root));
            }
            case "brands" -> {
              Subquery<String> sub = query.subquery(String.class);
              Root<Audit> a = sub.from(Audit.class);
              var brand = a.join("store", JoinType.LEFT).join("brand", JoinType.LEFT);
              Expression<String> expr =
                  cb.<String>selectCase()
                      .when(cb.isNotNull(brand.get("name")), brand.get("name"))
                      .when(cb.isNotNull(a.get("hotel")), cb.literal("Oyo"))
                      .otherwise(cb.nullLiteral(String.class));
              yield sub.select(cb.least(expr)).where(cb.equal(a.get("proforma"), root));
            }
            case "auditTypes" -> {
              Subquery<String> sub = query.subquery(String.class);
              Root<Audit> a = sub.from(Audit.class);
              var storeJoin = a.join("store", JoinType.LEFT);
              Expression<String> expr =
                  cb.<String>selectCase()
                      .when(cb.equal(storeJoin.get("storeType"), StoreType.STORE), cb.literal("Store"))
                      .when(
                          cb.equal(storeJoin.get("storeType"), StoreType.DISTRIBUTOR),
                          cb.literal("Distributor"))
                      .when(
                          cb.equal(storeJoin.get("storeType"), StoreType.WAREHOUSE),
                          cb.literal("Warehouse"))
                      .otherwise(cb.nullLiteral(String.class));
              yield sub.select(cb.least(expr)).where(cb.equal(a.get("proforma"), root));
            }
            case "auditsCnt" -> {
              Subquery<Long> sub = query.subquery(Long.class);
              Root<Audit> a = sub.from(Audit.class);
              yield sub.select(cb.count(a)).where(cb.equal(a.get("proforma"), root));
            }
            default -> root.get("id");
          };
      AgGridFilterSupport.applyOrderByNullsLast(root, query, cb, sortExpr, ascending);
      return null;
    };
  }
}
