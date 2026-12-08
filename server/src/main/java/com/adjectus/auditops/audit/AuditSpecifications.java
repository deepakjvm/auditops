package com.adjectus.auditops.audit;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StoreService;
import com.adjectus.auditops.store.StoreType;

public class AuditSpecifications {
  public static Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> {
      if (clientId == null) {
        return null;
      }
      var storeJoin = root.join("store", JoinType.LEFT);
      return cb.equal(storeJoin.join("brand", JoinType.LEFT).join("client", JoinType.LEFT).get("id"), clientId);
    };
  }

  public static Specification<Audit> hasStoreNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null) {
        return null;
      }
      String pattern = "%" + search.toLowerCase() + "%";
      var storeJoin = root.join("store", JoinType.LEFT);
      var hotelJoin = root.join("hotel", JoinType.LEFT);
      return cb.or(
          cb.like(cb.lower(storeJoin.get("name")), pattern),
          cb.like(cb.lower(hotelJoin.get("oyoName")), pattern),
          cb.like(cb.lower(hotelJoin.get("name")), pattern));
    };
  }

  public static Specification<Audit> hasClientNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null || search.isBlank()) {
        return null;
      }
      String qLower = search.toLowerCase().trim();
      String pattern = "%" + qLower + "%";
      var clientJoin = root.join("store", JoinType.LEFT)
          .join("brand", JoinType.LEFT)
          .join("client", JoinType.LEFT);
      if ("oyo".contains(qLower)) {
        return cb.or(
            cb.like(cb.lower(clientJoin.get("name")), pattern),
            cb.isNotNull(root.get("hotel")));
      }
      return cb.like(cb.lower(clientJoin.get("name")), pattern);
    };
  }

  public static Specification<Audit> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      var storeCity = root.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
      var hotelCity = root.join("hotel", JoinType.LEFT)
          .join("address", JoinType.LEFT)
          .join("city", JoinType.LEFT);
      return cb.or(cb.equal(storeCity.get("id"), cityId), cb.equal(hotelCity.get("id"), cityId));
    };
  }

  public static Specification<Audit> hasBrandId(Long brandId) {
    return (root, query, cb) -> {
      if (brandId == null) {
        return null;
      }
      var storeJoin = root.join("store", JoinType.LEFT);
      return cb.equal(storeJoin.join("brand", JoinType.LEFT).get("id"), brandId);
    };
  }

  public static Specification<Audit> hasVendorId(Long vendorId) {
    return (root, query, cb) -> {
      if (vendorId == null) {
        return null;
      }
      Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
      Root<AssignedAgent> av = subquery.from(AssignedAgent.class);
      subquery
          .select(av)
          .where(
              cb.equal(av.get("audit"), root),
              cb.equal(av.get("variable").get("vendor").get("id"), vendorId));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasFreelancerId(Long freelancerId) {
    return (root, query, cb) -> {
      if (freelancerId == null) {
        return null;
      }
      Subquery<AssignedFreelancer> subquery = query.subquery(AssignedFreelancer.class);
      Root<AssignedFreelancer> af = subquery.from(AssignedFreelancer.class);
      subquery
          .select(af)
          .where(
              cb.equal(af.get("audit"), root),
              cb.equal(af.get("freelancer").get("id"), freelancerId));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasEmployeeId(Long employeeId) {
    return (root, query, cb) -> {
      if (employeeId == null) {
        return null;
      }
      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> ae = subquery.from(AssignedEmployee.class);
      subquery
          .select(ae)
          .where(
              cb.equal(ae.get("audit"), root), cb.equal(ae.get("internalAuditor").get("id"), employeeId));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasZone(String zone) {
    return (root, query, cb) -> {
      if (zone == null || zone.isBlank()) {
        return null;
      }
      String normZone = zone.toLowerCase().trim();
      var storeCity = root.join("store", JoinType.LEFT).join("city", JoinType.LEFT);
      var hotelCity = root.join("hotel", JoinType.LEFT)
          .join("address", JoinType.LEFT)
          .join("city", JoinType.LEFT);
      return cb.or(
          cb.equal(cb.lower(storeCity.get("zone")), normZone),
          cb.equal(cb.lower(hotelCity.get("zone")), normZone));
    };
  }

  public static Specification<Audit> hasStoreType(String storeType) {
    return (root, query, cb) -> {
      if (storeType == null || storeType.isBlank()) {
        return null;
      }
      StoreType parsed = StoreService.parseStoreType(storeType);
      if (parsed == null) {
        return cb.disjunction();
      }
      return cb.equal(root.join("store", JoinType.LEFT).get("storeType"), parsed);
    };
  }

  public static Specification<Audit> hasVariableId(Long variableId) {
    return (root, query, cb) -> {
      if (variableId == null) {
        return null;
      }
      Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
      Root<AssignedAgent> av = subquery.from(AssignedAgent.class);
      subquery
          .select(av)
          .where(
              cb.equal(av.get("audit"), root), cb.equal(av.get("variable").get("id"), variableId));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasAuditDateBetween(DateRange scheduledDate) {
    return (root, query, cb) -> {
      if (scheduledDate == null) {
        return null;
      }
      if (scheduledDate.from() != null && scheduledDate.to() != null) {
        return cb.between(root.get("auditDate"), scheduledDate.from(), scheduledDate.to());
      } else if (scheduledDate.from() != null) {
        return cb.greaterThanOrEqualTo(root.get("auditDate"), scheduledDate.from());
      } else if (scheduledDate.to() != null) {
        return cb.lessThanOrEqualTo(root.get("auditDate"), scheduledDate.to());
      }
      return null;
    };
  }

  public static Specification<Audit> hasScheduledDateBetween(DateRange scheduledDate) {
    return hasAuditDateBetween(scheduledDate);
  }

  public static Specification<Audit> hasCreationDateBetween(DateRange creationDate) {
    return (root, query, cb) -> {
      if (creationDate == null) {
        return null;
      }
      if (creationDate.from() != null && creationDate.to() != null) {
        return cb.between(
            root.get("proforma").get("creationDate"), creationDate.from(), creationDate.to());
      } else if (creationDate.from() != null) {
        return cb.greaterThanOrEqualTo(
            root.get("proforma").get("creationDate"), creationDate.from());
      } else if (creationDate.to() != null) {
        return cb.lessThanOrEqualTo(root.get("proforma").get("creationDate"), creationDate.to());
      }
      return null;
    };
  }

  public static Specification<Audit> hasStatus(String status) {
    if (status == null || status.isBlank() || "all".equalsIgnoreCase(status.trim())) {
      return (root, query, cb) -> null;
    }
    return switch (status.toLowerCase().trim()) {
      case "pending" -> isPendingCompletion();
      case "unscheduled" -> isUnscheduled();
      case "unassigned" -> isUnassigned();
      case "missed" -> isScheduledMissed();
      case "due" -> isAllocated().and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("auditDate"), LocalDate.now()));
      case "upcoming" -> isAllocated().and((root, query, cb) -> cb.greaterThan(root.get("auditDate"), LocalDate.now()));
      case "today" -> isScheduledToday();
      case "running" -> isRunning();
      case "tomorrow" -> isScheduledTomorrow();
      case "in_review", "inreview", "in-review" -> isInReview();
      case "rejected" -> isRejected();
      case "completed" -> isCompleted();
      case "cancelled" -> isCancelled();
      case "rescheduled" -> isRescheduled();
      default ->
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, status + " is not a valid audit status");
    };
  }

  public static Specification<Audit> forProjectManager(String pmEmail) {
    return (root, query, cb) -> {
      if (pmEmail == null || pmEmail.isBlank()) {
        return null;
      }
      return cb.equal(
          cb.lower(root.get("proforma").get("projectManager").get("email")),
          pmEmail.toLowerCase().trim());
    };
  }

  public static Specification<Audit> forProjectManagerId(Long pmId) {
    return (root, query, cb) -> {
      if (pmId == null) {
        return null;
      }
      return cb.equal(root.get("proforma").get("projectManager").get("id"), pmId);
    };
  }

  public static Specification<Audit> isOyoPool() {
    return (root, query, cb) -> {
      var pmJoin = root.join("proforma", JoinType.LEFT)
          .join("projectManager", JoinType.LEFT);
      return cb.or(
          cb.isNotNull(root.get("hotel")),
          cb.isTrue(pmJoin.get("isOyo")));
    };
  }

  public static Specification<Audit> isNotOyoPool() {
    return (root, query, cb) -> {
      var pmJoin = root.join("proforma", JoinType.LEFT)
          .join("projectManager", JoinType.LEFT);
      return cb.and(
          cb.isNull(root.get("hotel")),
          cb.or(
              cb.isNull(pmJoin.get("id")),
              cb.isNull(pmJoin.get("isOyo")),
              cb.isFalse(pmJoin.get("isOyo"))));
    };
  }

  public static Specification<Audit> scopeToCurrentUser() {
    if (SecurityUtils.isCurrentUserOyoPm()) {
      return isOyoPool();
    }
    if (SecurityUtils.isCurrentUserPm()) {
      return SecurityUtils.getCurrentUserEmail()
          .map(
              email -> {
                Specification<Audit> forPm = AuditSpecifications.forProjectManager(email);
                Specification<Audit> asAuditor =
                    (root, query, cb) -> {
                      Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
                      Root<AssignedEmployee> ae = subquery.from(AssignedEmployee.class);
                      subquery
                          .select(ae)
                          .where(
                              cb.equal(ae.get("audit"), root),
                              cb.equal(
                                  cb.lower(ae.get("internalAuditor").get("email")),
                                  email.toLowerCase().trim()));
                      return cb.exists(subquery);
                    };
                return forPm.or(asAuditor);
              })
          .orElse((root, query, cb) -> cb.disjunction());
    }
    return (root, query, cb) -> null;
  }

  public static Specification<Audit> isCancelled() {
    Specification<Audit> cancelled = (root, query, cb) -> cb.isNotNull(root.get("cancelled"));
    return cancelled.and(scopeToCurrentUser());
  }

  public static Specification<Audit> hasCancelledDateBetween(DateRange cancelledDate) {
    return (root, query, cb) -> {
      if (cancelledDate == null) {
        return null;
      }
      if (cancelledDate.from() != null && cancelledDate.to() != null) {
        return cb.between(root.get("cancelled").get("date"), cancelledDate.from(), cancelledDate.to());
      } else if (cancelledDate.from() != null) {
        return cb.greaterThanOrEqualTo(root.get("cancelled").get("date"), cancelledDate.from());
      } else if (cancelledDate.to() != null) {
        return cb.lessThanOrEqualTo(root.get("cancelled").get("date"), cancelledDate.to());
      }
      return null;
    };
  }

  public static Specification<Audit> hasProformaId(Long proformaId) {
    Specification<Audit> hasPi = (root, query, cb) -> cb.equal(root.get("proforma").get("id"), proformaId);
    return hasPi.and(scopeToCurrentUser());
  }

  public static Specification<Audit> isPendingCompletion() {
    return (root, query, cb) -> {
      Subquery<Long> subquery = query.subquery(Long.class);
      Root<Completed> c = subquery.from(Completed.class);
      subquery
          .select(c.get("id"))
          .where(
              cb.equal(root.get("completed"), c),
              cb.or(
                  cb.equal(c.get("status"), "APPROVED"),
                  cb.and(
                      cb.isNull(c.get("status")),
                      cb.isNotNull(c.get("approvedAt")))));
      return cb.and(cb.isNull(root.get("cancelled")), cb.not(cb.exists(subquery)));
    };
  }

  public static Specification<Audit> isUnscheduled() {
    Specification<Audit> unscheduled =
        (root, query, cb) -> {
          Subquery<Long> subquery = query.subquery(Long.class);
          Root<Completed> c = subquery.from(Completed.class);
          subquery
              .select(c.get("id"))
              .where(
                  cb.equal(root.get("completed"), c),
                  cb.or(
                      cb.equal(c.get("status"), "APPROVED"),
                      cb.and(
                          cb.isNull(c.get("status")),
                          cb.isNotNull(c.get("approvedAt")))));
          return cb.and(
              cb.isNull(root.get("auditDate")),
              cb.isNull(root.get("cancelled")),
              cb.not(cb.exists(subquery)));
        };
    return unscheduled.and(scopeToCurrentUser());
  }

  public static Specification<Audit> isRescheduled() {
    return (root, query, cb) -> {
      Subquery<Long> subquery = query.subquery(Long.class);
      Root<AuditRescheduling> ar = subquery.from(AuditRescheduling.class);
      subquery.select(ar.get("id")).where(cb.equal(ar.get("audit"), root));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> isPending() {
    Specification<Audit> unscheduled = (root, query, cb) -> cb.isNull(root.get("auditDate"));
    Specification<Audit> hasNoAssignedEmployee =
        (root, query, cb) -> {
          Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
          Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

          subquery.select(assignedEmployee).where(cb.equal(assignedEmployee.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedFreelancer =
        (root, query, cb) -> {
          Subquery<AssignedFreelancer> subquery = query.subquery(AssignedFreelancer.class);
          Root<AssignedFreelancer> assignedFreelancer = subquery.from(AssignedFreelancer.class);

          subquery
              .select(assignedFreelancer)
              .where(cb.equal(assignedFreelancer.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedAgent =
        (root, query, cb) -> {
          Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
          Root<AssignedAgent> assignedAgent = subquery.from(AssignedAgent.class);

          subquery.select(assignedAgent).where(cb.equal(assignedAgent.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> notCompleted = isNotCompletedOrSubmitted();
    return unscheduled
        .and(hasNoAssignedEmployee)
        .and(hasNoAssignedFreelancer)
        .and(hasNoAssignedAgent)
        .and(notCompleted)
        .and(isNotCancelled())
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isNotCompletedOrSubmitted() {
    return (root, query, cb) -> {
      Subquery<Long> subquery = query.subquery(Long.class);
      Root<Completed> c = subquery.from(Completed.class);
      subquery
          .select(c.get("id"))
          .where(
              cb.equal(root.get("completed"), c),
              cb.or(
                  cb.equal(c.get("status"), "APPROVED"),
                  cb.equal(c.get("status"), "IN_REVIEW"),
                  cb.equal(c.get("status"), "REJECTED"),
                  cb.and(cb.isNull(c.get("status")), cb.isNotNull(c.get("approvedAt")))));
      return cb.not(cb.exists(subquery));
    };
  }

  public static Specification<Audit> isNotCancelled() {
    return (root, query, cb) -> cb.isNull(root.get("cancelled"));
  }

  public static Specification<Audit> isUnassigned() {
    Specification<Audit> hasNoAssignedEmployee =
        (root, query, cb) -> {
          Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
          Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

          subquery.select(assignedEmployee).where(cb.equal(assignedEmployee.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedFreelancer =
        (root, query, cb) -> {
          Subquery<AssignedFreelancer> subquery = query.subquery(AssignedFreelancer.class);
          Root<AssignedFreelancer> assignedFreelancer = subquery.from(AssignedFreelancer.class);

          subquery
              .select(assignedFreelancer)
              .where(cb.equal(assignedFreelancer.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedAgent =
        (root, query, cb) -> {
          Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
          Root<AssignedAgent> assignedAgent = subquery.from(AssignedAgent.class);

          subquery.select(assignedAgent).where(cb.equal(assignedAgent.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> notCompleted = isNotCompletedOrSubmitted();
    return hasNoAssignedEmployee
        .and(hasNoAssignedFreelancer)
        .and(hasNoAssignedAgent)
        .and(isNotCancelled())
        .and(notCompleted)
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledFuture() {
    Specification<Audit> hasNotArrived =
        (root, query, cb) ->
            cb.and(
                cb.isNotNull(root.get("auditDate")),
                cb.greaterThan(root.get("auditDate"), LocalDate.now()));
    return isUnassigned().and(hasNotArrived);
  }

  public static Specification<Audit> isScheduledMissed() {
    LocalDate today = LocalDate.now();
    LocalDate yesterday = today.minusDays(1);
    LocalTime now = LocalTime.now();
    Specification<Audit> hasPassed =
        (root, query, cb) -> {
          Predicate hasTimes =
              cb.and(cb.isNotNull(root.get("timeFrom")), cb.isNotNull(root.get("timeTo")));
          var storeJoin = root.join("store", JoinType.LEFT);
          Predicate isNightShift =
              cb.or(
                  cb.and(hasTimes, cb.lessThan(root.get("timeTo"), root.get("timeFrom"))),
                  cb.and(cb.not(hasTimes), cb.equal(storeJoin.get("shift"), Shift.NIGHT_SHIFT)));

          Predicate beforeYesterday = cb.lessThan(root.get("auditDate"), yesterday);

          Predicate scheduledYesterday =
              cb.and(
                  cb.equal(root.get("auditDate"), yesterday),
                  cb.or(
                      cb.not(isNightShift),
                      cb.and(
                          cb.isNotNull(root.get("timeTo")),
                          cb.lessThanOrEqualTo(root.get("timeTo"), now))));

          Predicate scheduledToday =
              cb.and(
                  cb.equal(root.get("auditDate"), today),
                  cb.or(
                      cb.and(
                          cb.isNotNull(root.get("timeTo")),
                          cb.not(isNightShift),
                          cb.lessThanOrEqualTo(root.get("timeTo"), now)),
                      cb.and(
                          cb.isNull(root.get("timeTo")),
                          cb.isNotNull(root.get("timeFrom")),
                          cb.lessThanOrEqualTo(root.get("timeFrom"), now))));

          Predicate hasMultiDayEnd =
              cb.and(
                  cb.isNotNull(root.get("endDate")),
                  cb.greaterThan(root.get("endDate"), root.get("auditDate")));
          Predicate singleDayScope =
              cb.or(
                  cb.isNull(root.get("endDate")),
                  cb.lessThanOrEqualTo(root.get("endDate"), root.get("auditDate")));

          Predicate multiDayPassed =
              cb.and(
                  hasMultiDayEnd,
                  cb.or(
                      cb.lessThan(root.get("endDate"), today),
                      cb.and(
                          cb.equal(root.get("endDate"), today),
                          cb.isNotNull(root.get("timeTo")),
                          cb.lessThanOrEqualTo(root.get("timeTo"), now))));

          Predicate singleDayPassed =
              cb.and(
                  singleDayScope,
                  cb.or(beforeYesterday, scheduledYesterday, scheduledToday));

          return cb.and(
              cb.isNotNull(root.get("auditDate")),
              cb.or(multiDayPassed, singleDayPassed));
        };
    return isUnassigned().and(hasPassed);
  }

  public static Specification<Audit> isAllocated() {
    Specification<Audit> hasAssignedEmployees =
        (root, query, cb) -> {
          Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
          Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

          subquery.select(assignedEmployee).where(cb.equal(assignedEmployee.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> hasAssignedFreelancers =
        (root, query, cb) -> {
          Subquery<AssignedFreelancer> subquery = query.subquery(AssignedFreelancer.class);
          Root<AssignedFreelancer> assignedFreelancer = subquery.from(AssignedFreelancer.class);

          subquery
              .select(assignedFreelancer)
              .where(cb.equal(assignedFreelancer.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> hasAssignedAgents =
        (root, query, cb) -> {
          Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
          Root<AssignedAgent> assignedAgent = subquery.from(AssignedAgent.class);

          subquery.select(assignedAgent).where(cb.equal(assignedAgent.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> notCompleted = isNotCompletedOrSubmitted();
    return Specification.where(
            hasAssignedEmployees
                .or(hasAssignedFreelancers)
                .or(hasAssignedAgents))
        .and(notCompleted)
        .and(isNotCancelled())
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isCompleted() {
    Specification<Audit> completed =
        (root, query, cb) ->
            cb.and(
                cb.isNotNull(root.get("completed")),
                cb.equal(root.get("completed").get("status"), "APPROVED"),
                cb.isNotNull(root.get("completed").get("approvedAt")));
    return completed.and(scopeToCurrentUser());
  }

  public static Specification<Audit> isInReview() {
    Specification<Audit> inReview =
        (root, query, cb) ->
            cb.and(
                cb.isNotNull(root.get("completed")),
                cb.or(
                    cb.equal(root.get("completed").get("status"), "IN_REVIEW"),
                    cb.equal(root.get("completed").get("status"), "REJECTED")));
    return inReview.and(scopeToCurrentUser());
  }

  public static Specification<Audit> isRejected() {
    Specification<Audit> rejected =
        (root, query, cb) ->
            cb.and(
                cb.isNotNull(root.get("completed")),
                cb.equal(root.get("completed").get("status"), "REJECTED"));
    return rejected.and(scopeToCurrentUser());
  }

  public static Specification<Audit> isUpcoming() {
    Specification<Audit> hasScheduledDate =
        (root, query, cb) -> cb.isNotNull(root.get("auditDate"));
    Specification<Audit> hasNotStarted =
        (root, query, cb) -> cb.greaterThan(root.get("auditDate"), LocalDate.now());
    return hasScheduledDate.and(hasNotStarted).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledToday() {
    LocalDate today = LocalDate.now();
    Specification<Audit> startsToday =
        (root, query, cb) -> cb.equal(root.get("auditDate"), today);
    return startsToday
        .and(isPendingCompletion())
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isRunning() {
    LocalDate today = LocalDate.now();
    LocalDate yesterday = today.minusDays(1);
    Specification<Audit> activeWindow =
        (root, query, cb) -> {
          Predicate startsToday = cb.equal(root.get("auditDate"), today);
          Predicate multiDaySpan =
              cb.and(
                  cb.isNotNull(root.get("endDate")),
                  cb.lessThanOrEqualTo(root.get("auditDate"), today),
                  cb.greaterThanOrEqualTo(root.get("endDate"), today));
          Predicate singleDayYesterdayNightShift =
              cb.and(
                  cb.equal(root.get("auditDate"), yesterday),
                  cb.or(
                      cb.isNull(root.get("endDate")),
                      cb.lessThanOrEqualTo(root.get("endDate"), root.get("auditDate"))),
                  cb.or(
                      cb.equal(root.join("store", JoinType.LEFT).get("shift"), Shift.NIGHT_SHIFT),
                      cb.and(
                          cb.isNotNull(root.get("timeFrom")),
                          cb.isNotNull(root.get("timeTo")),
                          cb.lessThan(root.get("timeTo"), root.get("timeFrom")))));
          return cb.or(startsToday, multiDaySpan, singleDayYesterdayNightShift);
        };
    return activeWindow
        .and(isAllocated())
        .and(isPendingCompletion())
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledTomorrow() {
    Specification<Audit> isScheduledTomorrow =
        (root, query, cb) -> cb.equal(root.get("auditDate"), LocalDate.now().plusDays(1));
    return isScheduledTomorrow.and(isPendingCompletion()).and(scopeToCurrentUser());
  }


  public static Specification<Audit> isScheduledThisWeek() {
    Specification<Audit> isScheduledThisWeek =
        (root, query, cb) ->
            cb.between(
                root.get("auditDate"),
                LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
    return isScheduledThisWeek.and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledNext7Days() {
    Specification<Audit> isNext7Days =
        (root, query, cb) ->
            cb.between(root.get("auditDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    return isNext7Days.and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isAllocatedNext7Days() {
    Specification<Audit> isNext7Days =
        (root, query, cb) ->
            cb.between(root.get("auditDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    Specification<Audit> hasAssignedEmployees =
        (root, query, cb) -> {
          Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
          Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

          subquery.select(assignedEmployee).where(cb.equal(assignedEmployee.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> hasAssignedAgents =
        (root, query, cb) -> {
          Subquery<AssignedAgent> subquery = query.subquery(AssignedAgent.class);
          Root<AssignedAgent> assignedAgent = subquery.from(AssignedAgent.class);

          subquery.select(assignedAgent).where(cb.equal(assignedAgent.get("audit"), root));

          return cb.exists(subquery);
        };
    return isNext7Days.and(hasAssignedEmployees.or(hasAssignedAgents)).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isNext7Days() {
    Specification<Audit> hasScheduledDate =
        (root, query, cb) -> cb.isNotNull(root.get("auditDate"));
    Specification<Audit> isWithinNext7Days =
        (root, query, cb) ->
            cb.between(root.get("auditDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    return hasScheduledDate.and(isWithinNext7Days).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledWithin2Days() {
    return (root, query, cb) ->
        cb.between(
            root.get("auditDate"), LocalDate.now().plusDays(1), LocalDate.now().plusDays(2));
  }

  public static Specification<Audit> wasRequested7DaysAgo() {
    return (root, query, cb) ->
        cb.lessThan(root.get("proforma").get("creationDate"), LocalDate.now().minusDays(7));
  }

  public static Specification<Audit> hasBillingStatus(String billingStatus) {
    return (root, query, cb) -> {
      if (billingStatus == null || billingStatus.isBlank() || "ALL".equalsIgnoreCase(billingStatus)) {
        return null;
      }
      if ("APPROVED".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
        return cb.equal(brJoin.get("status"), "APPROVED");
      }
      if ("NOT_SUBMITTED".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.LEFT);
        return cb.or(
            cb.isNull(brJoin.get("id")),
            cb.equal(brJoin.get("status"), "NOT_SUBMITTED"));
      }
      if ("PENDING_APPROVAL".equalsIgnoreCase(billingStatus) || "PENDING_PM_REVIEW".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
        return cb.equal(brJoin.get("status"), "PENDING_APPROVAL");
      }
      if ("DISPUTED_SENT".equalsIgnoreCase(billingStatus) || "SENT_TO_AUDITOR".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
        return cb.and(
            cb.equal(brJoin.get("status"), "DISPUTED"),
            cb.or(
                cb.isNull(brJoin.get("disputeStatus")),
                cb.equal(brJoin.get("disputeStatus"), "SENT_TO_AUDITOR")));
      }
      if ("DISPUTED_RESPONDED".equalsIgnoreCase(billingStatus) || "RESPONDED_BY_AUDITOR".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
        return cb.and(
            cb.equal(brJoin.get("status"), "DISPUTED"),
            cb.equal(brJoin.get("disputeStatus"), "RESPONDED_BY_AUDITOR"));
      }
      if ("DISPUTED".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
        return cb.equal(brJoin.get("status"), "DISPUTED");
      }
      if ("NON_DISPUTED".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.LEFT);
        return cb.or(
            cb.isNull(brJoin.get("id")),
            cb.and(
                cb.notEqual(brJoin.get("status"), "DISPUTED"),
                cb.notEqual(brJoin.get("status"), "APPROVED")));
      }
      if ("NOT_APPROVED".equalsIgnoreCase(billingStatus) || "BILLING_ACTIVE".equalsIgnoreCase(billingStatus)) {
        jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
            root.join("billingRequest", jakarta.persistence.criteria.JoinType.LEFT);
        return cb.or(
            cb.isNull(brJoin.get("id")),
            cb.notEqual(brJoin.get("status"), "APPROVED"));
      }
      jakarta.persistence.criteria.Join<Audit, com.adjectus.auditops.billing.BillingRequest> brJoin =
          root.join("billingRequest", jakarta.persistence.criteria.JoinType.INNER);
      return cb.equal(brJoin.get("status"), billingStatus);
    };
  }
}
