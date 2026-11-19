package com.adjectus.auditops.freelancer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FreelancerService {
  private final FreelancerRepository repo;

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
}
