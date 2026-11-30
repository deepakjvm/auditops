package com.adjectus.auditops.vendor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.vendor.dto.VendorResponse;
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.vendor.dto.VendorWorkload;

@Service
public class VendorService {
  private final VendorRepository repo;
  private final AssignedAgentRepository assignedAgentRepo;

  @Autowired(required = false)
  private AuditRepository auditRepo;

  public VendorService(
      VendorRepository vendorRepository, AssignedAgentRepository assignedAgentRepository) {
    this.repo = vendorRepository;
    this.assignedAgentRepo = assignedAgentRepository;
  }

  public Page<Vendor> getAll(Pageable pageable) {
    return getAll(null, pageable);
  }

  public Page<Vendor> getAll(Boolean active, Pageable pageable) {
    return getAll(active, (Boolean) null, pageable);
  }

  public Page<Vendor> getAll(Boolean active, Boolean isOyo, Pageable pageable) {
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

  public Page<Vendor> getAll(Boolean active, String createdByEmail, Pageable pageable) {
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

  public Page<Vendor> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, (Boolean) null, pageable);
  }

  public Page<Vendor> getAllWithFilter(String q, Boolean active, Pageable pageable) {
    return getAllWithFilter(q, active, (Boolean) null, pageable);
  }

  public Page<Vendor> getAllWithFilter(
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
            predicates.add(cb.or(name, phone));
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

  public Page<Vendor> getAllWithFilter(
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
            predicates.add(cb.or(name, phone));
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

  public Optional<Vendor> getOne(long id) {
    return repo.findById(id);
  }

  public List<Vendor> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Vendor create(Vendor vendor) {
    return repo.save(vendor);
  }

  public Vendor update(Vendor vendor) {
    return repo.save(vendor);
  }

  public void delete(Vendor vendor) {
    repo.delete(vendor);
  }

  public List<VendorWorkload> getVendorWorkload(Sort sort, DateRange dateRange) {
    return getVendorWorkload(sort, dateRange, null);
  }

  public List<VendorWorkload> getVendorWorkload(
      Sort sort, DateRange dateRange, String targetPmEmail) {
    Pageable pageable = Pageable.unpaged();
    String rawPmEmail =
        SecurityUtils.isCurrentUserPm()
            ? SecurityUtils.getCurrentUserEmail().orElse(null)
            : targetPmEmail;
    String pmEmail = rawPmEmail != null ? rawPmEmail.toLowerCase() : null;
    List<VendorWorkload> workloads =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? assignedAgentRepo.getVendorWorkload(
                    dateRange.from(), dateRange.to(), pmEmail, pageable)
                : assignedAgentRepo.getVendorWorkload(pmEmail, pageable));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<VendorWorkload> comp =
            switch (prop) {
              case "name" ->
                  Comparator.comparing(
                      v -> v.name() != null ? v.name() : "", String.CASE_INSENSITIVE_ORDER);
              case "pending", "assigned" ->
                  Comparator.comparing(v -> v.assigned() != null ? v.assigned() : 0L);
              case "agents", "variables" ->
                  Comparator.comparing(v -> v.variables() != null ? v.variables() : 0L);
              case "today" -> Comparator.comparing(v -> v.today() != null ? v.today() : 0L);
              case "completed" ->
                  Comparator.comparing(v -> v.completed() != null ? v.completed() : 0L);
              case "total" -> Comparator.comparing(v -> v.total() != null ? v.total() : 0L);
              case "id" -> Comparator.comparing(v -> v.id() != null ? v.id() : 0L);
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

  public List<VendorWorkload> getVendorWorkload(Sort sort) {
    return getVendorWorkload(sort, null);
  }

  public List<VendorWorkload> getVendorWorkload() {
    return getVendorWorkload(null, null);
  }

  public boolean hasOngoingAudits(Long id) {
    if (id == null || auditRepo == null) {
      return false;
    }
    return auditRepo.hasOngoingAuditsForVendor(id);
  }

  public Set<Long> getVendorIdsWithOngoingAudits() {
    if (auditRepo == null) {
      return Collections.emptySet();
    }
    List<Long> ids = auditRepo.findVendorIdsWithOngoingAudits();
    return ids != null ? new HashSet<>(ids) : Collections.emptySet();
  }

  public VendorResponse toResponse(Vendor vendor) {
    if (vendor == null) return null;
    return VendorResponse.from(vendor, hasOngoingAudits(vendor.getId()));
  }

  public VendorResponse toResponse(Vendor vendor, boolean hasOngoingAudits) {
    if (vendor == null) return null;
    return VendorResponse.from(vendor, hasOngoingAudits);
  }

  public List<VendorResponse> toResponses(List<Vendor> vendors) {
    if (vendors == null) return Collections.emptyList();
    Set<Long> ongoingIds = getVendorIdsWithOngoingAudits();
    return vendors.stream()
        .map(v -> VendorResponse.from(v, ongoingIds.contains(v.getId())))
        .toList();
  }
}
