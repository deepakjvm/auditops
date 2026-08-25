package com.adjectus.silver.util;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import com.adjectus.silver.dto.ScheduledDateRange;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

public class AuditSpecifications {
  public static Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> {
      if (clientId == null) {
        return null;
      }

      return cb.equal(root.get("client").get("id"), clientId);
    };
  }

  public static Specification<Audit> hasStoreNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null) {
        return null;
      }
      return cb.like(cb.lower(root.get("store").get("name")), "%" + search.toLowerCase() + "%");
    };
  }

  public static Specification<Audit> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      return cb.equal(root.get("city").get("id"), cityId);
    };
  }

  public static Specification<Audit> hasScheduledDateBetween(ScheduledDateRange scheduledDate) {
    return (root, query, cb) -> {
      if (scheduledDate == null) {
        return null;
      }

      return cb.between(root.get("scheduledDate"), scheduledDate.from(), scheduledDate.to());
    };
  }

  public static Specification<Audit> isUnscheduled() {
    return (root, query, cb) -> cb.isNull(root.get("scheduledDate"));
  }

  public static Specification<Audit> isScheduled() {
    return (root, query, cb) -> cb.isNotNull(root.get("scheduledDate"));
  }

  public static Specification<Audit> isNotOngoing() {
    return (root, query, cb) -> cb.greaterThan(root.get("scheduledDate"), LocalDate.now());
  }

  public static Specification<Audit> hasNoAssignedEmployees() {
    return (root, query, cb) -> {
      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

      subquery.select(assignedEmployee)
          .where(cb.equal(assignedEmployee.get("audit"), root));

      return cb.not(cb.exists(subquery));
    };
  }

  public static Specification<Audit> hasAssignedEmployees() {
    return (root, query, cb) -> {
      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

      subquery.select(assignedEmployee)
          .where(cb.equal(assignedEmployee.get("audit"), root));

      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasNoAssignedVendor() {
    return (root, query, cb) -> cb.isNull(root.get("vendor"));
  }

  public static Specification<Audit> hasAssignedVendor() {
    return (root, query, cb) -> cb.isNotNull(root.get("vendor"));
  }
}
