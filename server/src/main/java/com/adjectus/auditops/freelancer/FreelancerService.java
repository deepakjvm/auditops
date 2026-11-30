package com.adjectus.auditops.freelancer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.freelancer.dto.FreelancerResponse;
import com.adjectus.auditops.freelancer.dto.FreelancerWorkload;
import com.adjectus.auditops.security.SecurityUtils;

@Service
@RequiredArgsConstructor
public class FreelancerService {
  private final FreelancerRepository repo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;

  @Autowired(required = false)
  private AuditRepository auditRepo;

  public Page<Freelancer> getAll(Pageable pageable) {
    return getAll(null, pageable);
  }

  public Page<Freelancer> getAll(Boolean active, Pageable pageable) {
    return getAll(active, (Boolean) null, pageable);
  }

  public Page<Freelancer> getAll(Boolean active, Boolean isOyo, Pageable pageable) {
    if (active == null && isOyo == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          if (Boolean.TRUE.equals(isOyo)) {
            predicates.add(cb.isTrue(root.get("isOyo")));
          } else if (Boolean.FALSE.equals(isOyo)) {
            predicates.add(cb.or(cb.isNull(root.get("isOyo")), cb.isFalse(root.get("isOyo"))));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        },
        pageable);
  }

  public Page<Freelancer> getAll(Boolean active, String createdByEmail, Pageable pageable) {
    if (active == null && (createdByEmail == null || createdByEmail.isBlank())) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          if (createdByEmail != null && !createdByEmail.isBlank()) {
            predicates.add(
                cb.equal(cb.lower(root.get("createdByEmail")), createdByEmail.trim().toLowerCase()));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        },
        pageable);
  }

  public Page<Freelancer> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, (Boolean) null, pageable);
  }

  public Page<Freelancer> getAllWithFilter(String q, Boolean active, Pageable pageable) {
    return getAllWithFilter(q, active, (Boolean) null, pageable);
  }

  public Page<Freelancer> getAllWithFilter(
      String q, Boolean active, Boolean isOyo, Pageable pageable) {
    if ((q == null || q.isBlank()) && active == null && isOyo == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (q != null && !q.isBlank()) {
            String search = "%" + q.trim().toLowerCase() + "%";
            var name = cb.like(cb.lower(root.get("name")), search);
            var phone = cb.like(cb.lower(root.get("phoneNum")), search);
            var email = cb.like(cb.lower(root.get("email")), search);
            var location = cb.like(cb.lower(root.get("location")), search);
            predicates.add(cb.or(name, phone, email, location));
          }
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          if (Boolean.TRUE.equals(isOyo)) {
            predicates.add(cb.isTrue(root.get("isOyo")));
          } else if (Boolean.FALSE.equals(isOyo)) {
            predicates.add(cb.or(cb.isNull(root.get("isOyo")), cb.isFalse(root.get("isOyo"))));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        },
        pageable);
  }

  public Page<Freelancer> getAllWithFilter(
      String q, Boolean active, String createdByEmail, Pageable pageable) {
    if ((q == null || q.isBlank())
        && active == null
        && (createdByEmail == null || createdByEmail.isBlank())) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (q != null && !q.isBlank()) {
            String search = "%" + q.trim().toLowerCase() + "%";
            var name = cb.like(cb.lower(root.get("name")), search);
            var phone = cb.like(cb.lower(root.get("phoneNum")), search);
            var email = cb.like(cb.lower(root.get("email")), search);
            var location = cb.like(cb.lower(root.get("location")), search);
            predicates.add(cb.or(name, phone, email, location));
          }
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          if (createdByEmail != null && !createdByEmail.isBlank()) {
            predicates.add(
                cb.equal(cb.lower(root.get("createdByEmail")), createdByEmail.trim().toLowerCase()));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        },
        pageable);
  }

  public List<Freelancer> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Optional<Freelancer> getOne(long id) {
    return repo.findById(id);
  }

  public Freelancer create(Freelancer freelancer) {
    return repo.save(freelancer);
  }

  public Freelancer update(Freelancer freelancer) {
    return repo.save(freelancer);
  }

  public void delete(Freelancer freelancer) {
    repo.delete(freelancer);
  }

  public List<FreelancerWorkload> getWorkload(Sort sort, DateRange dateRange) {
    return getWorkload(sort, dateRange, null);
  }

  public List<FreelancerWorkload> getWorkload(
      Sort sort, DateRange dateRange, String targetPmEmail) {
    Pageable pageable = Pageable.unpaged();
    String rawPmEmail =
        SecurityUtils.isCurrentUserPm()
            ? SecurityUtils.getCurrentUserEmail().orElse(null)
            : targetPmEmail;
    String pmEmail = rawPmEmail != null ? rawPmEmail.toLowerCase() : null;
    List<FreelancerWorkload> workloads =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? assignedFreelancerRepo.getFreelancerWorkload(
                    dateRange.from(), dateRange.to(), pmEmail, pageable)
                : assignedFreelancerRepo.getFreelancerWorkload(pmEmail, pageable));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<FreelancerWorkload> comp =
            switch (prop) {
              case "name" ->
                  Comparator.comparing(
                      e -> e.name() != null ? e.name() : "", String.CASE_INSENSITIVE_ORDER);
              case "pending", "assigned" ->
                  Comparator.comparing(e -> e.assigned() != null ? e.assigned() : 0L);
              case "completed" ->
                  Comparator.comparing(e -> e.completed() != null ? e.completed() : 0L);
              case "total" -> Comparator.comparing(e -> e.total() != null ? e.total() : 0L);
              case "id" -> Comparator.comparing(e -> e.id() != null ? e.id() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          workloads.sort(comp);
          break;
        }
      }
    }
    return workloads;
  }

  public List<FreelancerWorkload> getWorkload(Sort sort) {
    return getWorkload(sort, null);
  }

  public List<FreelancerWorkload> getWorkload() {
    return getWorkload(null, null);
  }

  public boolean hasOngoingAudits(Long id) {
    if (id == null || auditRepo == null) {
      return false;
    }
    return auditRepo.hasOngoingAuditsForFreelancer(id);
  }

  public Set<Long> getFreelancerIdsWithOngoingAudits() {
    if (auditRepo == null) {
      return Collections.emptySet();
    }
    List<Long> ids = auditRepo.findFreelancerIdsWithOngoingAudits();
    return ids != null ? new HashSet<>(ids) : Collections.emptySet();
  }

  public FreelancerResponse toResponse(Freelancer fl) {
    if (fl == null) return null;
    return FreelancerResponse.from(fl, hasOngoingAudits(fl.getId()));
  }

  public FreelancerResponse toResponse(Freelancer fl, boolean hasOngoingAudits) {
    if (fl == null) return null;
    return FreelancerResponse.from(fl, hasOngoingAudits);
  }

  public List<FreelancerResponse> toResponses(List<Freelancer> freelancers) {
    if (freelancers == null) return Collections.emptyList();
    Set<Long> ongoingIds = getFreelancerIdsWithOngoingAudits();
    return freelancers.stream()
        .map(fl -> FreelancerResponse.from(fl, ongoingIds.contains(fl.getId())))
        .toList();
  }
}
