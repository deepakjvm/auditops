package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.DateRange;
import com.adjectus.silver.dto.response.AuditDetailResponse;
import com.adjectus.silver.dto.response.CityCount;
import com.adjectus.silver.dto.response.ClientCount;
import com.adjectus.silver.dto.response.Upcoming;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.AssignedVariable;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AssignedVarRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;

  @PersistenceContext private EntityManager entityManager;

  public AuditService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      AssignedVarRepository assignedVarRepository) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.assignedVarRepo = assignedVarRepository;
  }

  public long countDistinctClients(Specification<Audit> spec) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Long> cq = cb.createQuery(Long.class);
    Root<Audit> root = cq.from(Audit.class);
    if (spec != null) {
      Predicate predicate = spec.toPredicate(root, cq, cb);
      if (predicate != null) {
        cq.where(predicate);
      }
    }
    cq.select(cb.countDistinct(root.get("store").get("brand").get("client").get("id")));
    Long res = entityManager.createQuery(cq).getSingleResult();
    return res != null ? res : 0L;
  }

  public List<Upcoming> getAuditsForNext7Days(Sort sort) {
    Sort sorting = Sort.by("scheduledDate").ascending();
    if (sort != null && sort.isSorted()) {
      List<Sort.Order> mappedOrders = new ArrayList<>();
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        String mappedProp =
            switch (prop) {
              case "store" -> "store.name";
              case "city" -> "store.city.name";
              case "client" -> "store.brand.client.name";
              case "vendor" -> "vendor.name";
              case "scheduledDate" -> "scheduledDate";
              case "id" -> "id";
              default -> null;
            };
        if (mappedProp != null) {
          mappedOrders.add(new Sort.Order(order.getDirection(), mappedProp));
        }
      }
      if (!mappedOrders.isEmpty()) {
        sorting = Sort.by(mappedOrders);
      }
    }
    Pageable pageable = PageRequest.of(0, 1000, sorting);
    List<Audit> audits = repo.findAll(AuditSpecifications.isNext7Days(), pageable).getContent();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(audits);

    List<Upcoming> result =
        audits.stream()
            .map(
                (aud) ->
                    new Upcoming(
                        aud.getId(),
                        aud.getScheduledDate(),
                        aud.getStore().getName(),
                        aud.getStore().getCity().getName(),
                        aud.getStore().getBrand().getClient().getName(),
                        assignedEmps.stream()
                            .filter((ae) -> ae.getAudit().getId().equals(aud.getId()))
                            .map((ae) -> ae.getEmployee().getName())
                            .toList(),
                        aud.getVendor() != null ? aud.getVendor().getName() : null))
            .toList();

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        if ("employees".equals(order.getProperty())
            || "internalEmployees".equals(order.getProperty())) {
          Comparator<Upcoming> comp =
              Comparator.comparing(
                  u ->
                      u.internalEmployees().isEmpty()
                          ? ""
                          : String.join(", ", u.internalEmployees()),
                  String.CASE_INSENSITIVE_ORDER);
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          result = result.stream().sorted(comp).toList();
          break;
        }
      }
    }

    return result;
  }

  public List<Upcoming> getUpcoming() {
    return getAuditsForNext7Days(null);
  }

  public Long getTodayCount() {
    return repo.count(AuditSpecifications.isScheduledToday());
  }

  public List<CityCount> getAuditsByCity(Sort sort, DateRange dateRange) {
    List<CityCount> cities =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? repo.getAuditsByCity(dateRange.from(), dateRange.to())
                : repo.getAuditsByCity());

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<CityCount> comp =
            switch (prop) {
              case "city" ->
                  Comparator.comparing(
                      c -> c.getCity() != null ? c.getCity() : "", String.CASE_INSENSITIVE_ORDER);
              case "pending" ->
                  Comparator.comparing(c -> c.getPending() != null ? c.getPending() : 0L);
              case "scheduled" ->
                  Comparator.comparing(c -> c.getScheduled() != null ? c.getScheduled() : 0L);
              case "assigned" ->
                  Comparator.comparing(c -> c.getAssigned() != null ? c.getAssigned() : 0L);
              case "completed" ->
                  Comparator.comparing(c -> c.getCompleted() != null ? c.getCompleted() : 0L);
              case "total" -> Comparator.comparing(c -> c.getTotal() != null ? c.getTotal() : 0L);
              case "id" -> Comparator.comparing(c -> c.getId() != null ? c.getId() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          cities.sort(comp);
          break;
        }
      }
    }
    return cities;
  }

  public List<CityCount> getAuditsByCity(Sort sort) {
    return getAuditsByCity(sort, null);
  }

  public List<CityCount> getAuditsByCity() {
    return getAuditsByCity(null, null);
  }

  public List<ClientCount> getAuditsByClient(Sort sort, DateRange dateRange) {
    List<ClientCount> clients =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? repo.getAuditsByClient(dateRange.from(), dateRange.to())
                : repo.getAuditsByClient());

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<ClientCount> comp =
            switch (prop) {
              case "client" ->
                  Comparator.comparing(
                      c -> c.getClient() != null ? c.getClient() : "",
                      String.CASE_INSENSITIVE_ORDER);
              case "pending" ->
                  Comparator.comparing(c -> c.getPending() != null ? c.getPending() : 0L);
              case "scheduled" ->
                  Comparator.comparing(c -> c.getScheduled() != null ? c.getScheduled() : 0L);
              case "assigned" ->
                  Comparator.comparing(c -> c.getAssigned() != null ? c.getAssigned() : 0L);
              case "completed" ->
                  Comparator.comparing(c -> c.getCompleted() != null ? c.getCompleted() : 0L);
              case "total" -> Comparator.comparing(c -> c.getTotal() != null ? c.getTotal() : 0L);
              case "id" -> Comparator.comparing(c -> c.getId() != null ? c.getId() : 0L);
              default -> null;
            };
        if (comp != null) {
          if (order.isDescending()) {
            comp = comp.reversed();
          }
          clients.sort(comp);
          break;
        }
      }
    }
    return clients;
  }

  public List<ClientCount> getAuditsByClient(Sort sort) {
    return getAuditsByClient(sort, null);
  }

  public List<ClientCount> getAuditsByClient() {
    return getAuditsByClient(null, null);
  }

  public Optional<AuditDetailResponse> getAuditDetails(Long id) {
    Optional<Audit> opt = repo.findById(id);
    if (opt.isEmpty()) {
      return Optional.empty();
    }
    Audit audit = opt.get();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(List.of(audit));
    List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditIn(List.of(audit));

    String status = "pending";
    if (audit.getCancelled() != null) {
      status = "cancelled";
    } else if (audit.getCompleted() != null) {
      status = "completed";
    } else if (audit.getScheduledDate() == null) {
      status = "pending";
    } else if (audit.getVendor() != null || !assignedEmps.isEmpty()) {
      status = "assigned";
    } else {
      if (audit.getScheduledDate() != null && !audit.getScheduledDate().isAfter(LocalDate.now())) {
        status = "missed";
      } else {
        status = "scheduled";
      }
    }

    return Optional.of(
        new AuditDetailResponse(
            audit.getId(),
            status,
            audit.getStockQty(),
            audit.getStockValue(),
            audit.getScheduledDate(),
            audit.getScheduledAt(),
            audit.getAssignedAt(),
            audit.getStore(),
            audit.getProforma(),
            audit.getVendor(),
            audit.getCompleted(),
            audit.getCancelled(),
            assignedEmps,
            assignedVars));
  }
}
