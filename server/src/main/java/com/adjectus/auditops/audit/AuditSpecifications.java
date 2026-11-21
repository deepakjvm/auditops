package com.adjectus.auditops.audit;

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

public class AuditSpecifications {
  public static Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> {
      if (clientId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("brand").get("client").get("id"), clientId);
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

  public static Specification<Audit> hasClientNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null || search.isBlank()) {
        return null;
      }
      return cb.like(
          cb.lower(root.get("store").get("brand").get("client").get("name")),
          "%" + search.toLowerCase().trim() + "%");
    };
  }

  public static Specification<Audit> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("city").get("id"), cityId);
    };
  }

  public static Specification<Audit> hasBrandId(Long brandId) {
    return (root, query, cb) -> {
      if (brandId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("brand").get("id"), brandId);
    };
  }

  public static Specification<Audit> hasVendorId(Long vendorId) {
    return (root, query, cb) -> {
      if (vendorId == null) {
        return null;
      }
      Subquery<AssignedVendor> subquery = query.subquery(AssignedVendor.class);
      Root<AssignedVendor> av = subquery.from(AssignedVendor.class);
      subquery
          .select(av)
          .where(
              cb.equal(av.get("audit"), root), cb.equal(av.get("vendor").get("id"), vendorId));
      return cb.or(cb.equal(root.get("vendor").get("id"), vendorId), cb.exists(subquery));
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
      return cb.equal(cb.lower(root.get("store").get("city").get("zone")), zone.toLowerCase().trim());
    };
  }

  public static Specification<Audit> hasStoreType(String storeType) {
    return (root, query, cb) -> {
      if (storeType == null || storeType.isBlank()) {
        return null;
      }
      return cb.equal(cb.lower(root.get("store").get("storeType").get("name")), storeType.toLowerCase().trim());
    };
  }

  public static Specification<Audit> hasStoreTypeId(Long storeTypeId) {
    return (root, query, cb) -> {
      if (storeTypeId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("storeType").get("id"), storeTypeId);
    };
  }

  public static Specification<Audit> hasVariableId(Long variableId) {
    return (root, query, cb) -> {
      if (variableId == null) {
        return null;
      }
      Subquery<AssignedVariable> subquery = query.subquery(AssignedVariable.class);
      Root<AssignedVariable> av = subquery.from(AssignedVariable.class);
      subquery
          .select(av)
          .where(
              cb.equal(av.get("audit"), root), cb.equal(av.get("variable").get("id"), variableId));
      return cb.exists(subquery);
    };
  }

  public static Specification<Audit> hasScheduledDateBetween(DateRange scheduledDate) {
    return (root, query, cb) -> {
      if (scheduledDate == null) {
        return null;
      }
      if (scheduledDate.from() != null && scheduledDate.to() != null) {
        return cb.between(root.get("scheduledDate"), scheduledDate.from(), scheduledDate.to());
      } else if (scheduledDate.from() != null) {
        return cb.greaterThanOrEqualTo(root.get("scheduledDate"), scheduledDate.from());
      } else if (scheduledDate.to() != null) {
        return cb.lessThanOrEqualTo(root.get("scheduledDate"), scheduledDate.to());
      }
      return null;
    };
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
      case "scheduled" -> isScheduled().and(isPendingCompletion()).and(scopeToCurrentUser());
      case "missed" -> isScheduledMissed();
      case "assigned" -> isAllocated();
      case "due" -> isAllocated().and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("scheduledDate"), LocalDate.now()));
      case "today" -> isScheduledToday();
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
      var clientJoin = root.join("store", jakarta.persistence.criteria.JoinType.LEFT)
          .join("brand", jakarta.persistence.criteria.JoinType.LEFT)
          .join("client", jakarta.persistence.criteria.JoinType.LEFT);
      var pmJoin = root.join("proforma", jakarta.persistence.criteria.JoinType.LEFT)
          .join("projectManager", jakarta.persistence.criteria.JoinType.LEFT);
      return cb.or(
          cb.equal(cb.lower(clientJoin.get("name")), "oyo"),
          cb.isTrue(pmJoin.get("isOyo")));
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
              cb.isNull(root.get("scheduledDate")),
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
    Specification<Audit> unscheduled = (root, query, cb) -> cb.isNull(root.get("scheduledDate"));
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
    Specification<Audit> hasNoAssignedVariable =
        (root, query, cb) -> {
          Subquery<AssignedVariable> subquery = query.subquery(AssignedVariable.class);
          Root<AssignedVariable> assignedVariable = subquery.from(AssignedVariable.class);

          subquery.select(assignedVariable).where(cb.equal(assignedVariable.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedVendor =
        (root, query, cb) -> {
          Subquery<AssignedVendor> subquery = query.subquery(AssignedVendor.class);
          Root<AssignedVendor> assignedVendor = subquery.from(AssignedVendor.class);

          subquery.select(assignedVendor).where(cb.equal(assignedVendor.get("audit"), root));

          return cb.and(cb.isNull(root.get("vendor")), cb.not(cb.exists(subquery)));
        };
    Specification<Audit> notCompleted =
        (root, query, cb) -> {
          Subquery<Long> subquery = query.subquery(Long.class);
          Root<Completed> c = subquery.from(Completed.class);
          subquery
              .select(c.get("id"))
              .where(
                  cb.equal(root.get("completed"), c),
                  cb.or(
                      cb.equal(c.get("status"), "APPROVED"),
                      cb.equal(c.get("status"), "IN_REVIEW"),
                      cb.equal(c.get("status"), "REJECTED")));
          return cb.not(cb.exists(subquery));
        };
    return unscheduled
        .and(hasNoAssignedEmployee)
        .and(hasNoAssignedFreelancer)
        .and(hasNoAssignedVariable)
        .and(hasNoAssignedVendor)
        .and(notCompleted)
        .and(isNotCancelled())
        .and(scopeToCurrentUser());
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
    Specification<Audit> hasNoAssignedVariable =
        (root, query, cb) -> {
          Subquery<AssignedVariable> subquery = query.subquery(AssignedVariable.class);
          Root<AssignedVariable> assignedVariable = subquery.from(AssignedVariable.class);

          subquery.select(assignedVariable).where(cb.equal(assignedVariable.get("audit"), root));

          return cb.not(cb.exists(subquery));
        };
    Specification<Audit> hasNoAssignedVendor =
        (root, query, cb) -> {
          Subquery<AssignedVendor> subquery = query.subquery(AssignedVendor.class);
          Root<AssignedVendor> assignedVendor = subquery.from(AssignedVendor.class);

          subquery.select(assignedVendor).where(cb.equal(assignedVendor.get("audit"), root));

          return cb.and(cb.isNull(root.get("vendor")), cb.not(cb.exists(subquery)));
        };
    Specification<Audit> notCompleted =
        (root, query, cb) -> {
          Subquery<Long> subquery = query.subquery(Long.class);
          Root<Completed> c = subquery.from(Completed.class);
          subquery
              .select(c.get("id"))
              .where(
                  cb.equal(root.get("completed"), c),
                  cb.or(
                      cb.equal(c.get("status"), "APPROVED"),
                      cb.equal(c.get("status"), "IN_REVIEW"),
                      cb.equal(c.get("status"), "REJECTED")));
          return cb.not(cb.exists(subquery));
        };
    return hasNoAssignedEmployee
        .and(hasNoAssignedFreelancer)
        .and(hasNoAssignedVariable)
        .and(hasNoAssignedVendor)
        .and(isNotCancelled())
        .and(notCompleted)
        .and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduled() {
    return (root, query, cb) -> cb.isNotNull(root.get("scheduledDate"));
  }

  public static Specification<Audit> isScheduledFuture() {
    Specification<Audit> hasNotArrived =
        (root, query, cb) ->
            cb.and(
                cb.isNotNull(root.get("scheduledDate")),
                cb.greaterThan(root.get("scheduledDate"), LocalDate.now()));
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
          Predicate isNightShift =
              cb.or(
                  cb.and(hasTimes, cb.lessThan(root.get("timeTo"), root.get("timeFrom"))),
                  cb.and(cb.not(hasTimes), cb.equal(root.get("store").get("shift"), Shift.NIGHT_SHIFT)));

          Predicate beforeYesterday = cb.lessThan(root.get("scheduledDate"), yesterday);

          Predicate scheduledYesterday =
              cb.and(
                  cb.equal(root.get("scheduledDate"), yesterday),
                  cb.or(
                      cb.not(isNightShift),
                      cb.and(
                          cb.isNotNull(root.get("timeTo")),
                          cb.lessThanOrEqualTo(root.get("timeTo"), now))));

          Predicate scheduledToday =
              cb.and(
                  cb.equal(root.get("scheduledDate"), today),
                  cb.or(
                      cb.and(
                          cb.isNotNull(root.get("timeTo")),
                          cb.not(isNightShift),
                          cb.lessThanOrEqualTo(root.get("timeTo"), now)),
                      cb.and(
                          cb.isNull(root.get("timeTo")),
                          cb.isNotNull(root.get("timeFrom")),
                          cb.lessThanOrEqualTo(root.get("timeFrom"), now))));

          return cb.and(
              cb.isNotNull(root.get("scheduledDate")),
              cb.or(beforeYesterday, scheduledYesterday, scheduledToday));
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
    Specification<Audit> hasAssignedVariables =
        (root, query, cb) -> {
          Subquery<AssignedVariable> subquery = query.subquery(AssignedVariable.class);
          Root<AssignedVariable> assignedVariable = subquery.from(AssignedVariable.class);

          subquery.select(assignedVariable).where(cb.equal(assignedVariable.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> hasAssignedVendor =
        (root, query, cb) -> {
          Subquery<AssignedVendor> subquery = query.subquery(AssignedVendor.class);
          Root<AssignedVendor> assignedVendor = subquery.from(AssignedVendor.class);

          subquery.select(assignedVendor).where(cb.equal(assignedVendor.get("audit"), root));

          return cb.or(cb.isNotNull(root.get("vendor")), cb.exists(subquery));
        };
    Specification<Audit> notCompleted =
        (root, query, cb) -> {
          Subquery<Long> subquery = query.subquery(Long.class);
          Root<Completed> c = subquery.from(Completed.class);
          subquery
              .select(c.get("id"))
              .where(
                  cb.equal(root.get("completed"), c),
                  cb.or(
                      cb.equal(c.get("status"), "APPROVED"),
                      cb.equal(c.get("status"), "IN_REVIEW"),
                      cb.equal(c.get("status"), "REJECTED")));
          return cb.not(cb.exists(subquery));
        };
    return Specification.where(
            hasAssignedEmployees
                .or(hasAssignedFreelancers)
                .or(hasAssignedVariables)
                .or(hasAssignedVendor))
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
        (root, query, cb) -> cb.isNotNull(root.get("scheduledDate"));
    Specification<Audit> hasNotStarted =
        (root, query, cb) -> cb.greaterThan(root.get("scheduledDate"), LocalDate.now());
    return hasScheduledDate.and(hasNotStarted).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledToday() {
    LocalDate today = LocalDate.now();
    LocalDate yesterday = today.minusDays(1);
    Specification<Audit> isScheduledToday =
        (root, query, cb) ->
            cb.or(
                cb.equal(root.get("scheduledDate"), today),
                cb.and(
                    cb.equal(root.get("scheduledDate"), yesterday),
                    cb.or(
                        cb.equal(root.get("store").get("shift"), Shift.NIGHT_SHIFT),
                        cb.and(
                            cb.isNotNull(root.get("timeFrom")),
                            cb.isNotNull(root.get("timeTo")),
                            cb.lessThan(root.get("timeTo"), root.get("timeFrom"))))));
    return isScheduledToday.and(isPendingCompletion()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledTomorrow() {
    Specification<Audit> isScheduledTomorrow =
        (root, query, cb) -> cb.equal(root.get("scheduledDate"), LocalDate.now().plusDays(1));
    return isScheduledTomorrow.and(isPendingCompletion()).and(scopeToCurrentUser());
  }


  public static Specification<Audit> isScheduledThisWeek() {
    Specification<Audit> isScheduledThisWeek =
        (root, query, cb) ->
            cb.between(
                root.get("scheduledDate"),
                LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
    return isScheduledThisWeek.and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledNext7Days() {
    Specification<Audit> isNext7Days =
        (root, query, cb) ->
            cb.between(root.get("scheduledDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    return isNext7Days.and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isAllocatedNext7Days() {
    Specification<Audit> isNext7Days =
        (root, query, cb) ->
            cb.between(root.get("scheduledDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    Specification<Audit> hasAssignedEmployees =
        (root, query, cb) -> {
          Subquery<AssignedEmployee> subquery = query.subquery(AssignedEmployee.class);
          Root<AssignedEmployee> assignedEmployee = subquery.from(AssignedEmployee.class);

          subquery.select(assignedEmployee).where(cb.equal(assignedEmployee.get("audit"), root));

          return cb.exists(subquery);
        };
    Specification<Audit> hasAssignedVendor =
        (root, query, cb) -> {
          return cb.isNotNull(root.get("vendor"));
        };
    return isNext7Days.and(hasAssignedEmployees.or(hasAssignedVendor)).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isNext7Days() {
    Specification<Audit> hasScheduledDate =
        (root, query, cb) -> cb.isNotNull(root.get("scheduledDate"));
    Specification<Audit> isWithinNext7Days =
        (root, query, cb) ->
            cb.between(root.get("scheduledDate"), LocalDate.now(), LocalDate.now().plusDays(7));
    return hasScheduledDate.and(isWithinNext7Days).and(isNotCancelled()).and(scopeToCurrentUser());
  }

  public static Specification<Audit> isScheduledWithin2Days() {
    return (root, query, cb) ->
        cb.between(
            root.get("scheduledDate"), LocalDate.now().plusDays(1), LocalDate.now().plusDays(2));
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
