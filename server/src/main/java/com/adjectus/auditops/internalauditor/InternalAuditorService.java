package com.adjectus.auditops.internalauditor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload;
import com.adjectus.auditops.security.SecurityUtils;

@Service
public class InternalAuditorService {
  private final InternalAuditorRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;

  public InternalAuditorService(
      InternalAuditorRepository repo, AssignedEmpRepository assignedEmpRepository) {
    this.repo = repo;
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public Page<InternalAuditor> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(String q, Pageable pageable) {
    if (q == null || q.isBlank()) {
      return repo.findAll(pageable);
    }
    String search = q.trim();
    return repo
        .findByNameContainingIgnoreCaseOrPhoneNumContainingIgnoreCaseOrEmployeeCodeContainingIgnoreCaseOrLocationContainingIgnoreCase(
            search, search, search, search, pageable);
  }

  public Optional<InternalAuditor> getOne(long id) {
    return repo.findById(id);
  }

  public List<InternalAuditor> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public InternalAuditor create(InternalAuditor internalAuditor) {
    return repo.save(internalAuditor);
  }

  public InternalAuditor update(InternalAuditor internalAuditor) {
    return repo.save(internalAuditor);
  }

  public void delete(InternalAuditor internalAuditor) {
    repo.delete(internalAuditor);
  }

  public List<InternalAuditorWorkload> getWorkload(Sort sort, DateRange dateRange) {
    return getWorkload(sort, dateRange, null);
  }

  public List<InternalAuditorWorkload> getWorkload(
      Sort sort, DateRange dateRange, String targetPmEmail) {
    Pageable pageable = Pageable.unpaged();
    String rawPmEmail =
        SecurityUtils.isCurrentUserPm()
            ? SecurityUtils.getCurrentUserEmail().orElse(null)
            : targetPmEmail;
    String pmEmail = rawPmEmail != null ? rawPmEmail.toLowerCase() : null;
    List<InternalAuditorWorkload> workloads =
        new ArrayList<>(
            dateRange != null && dateRange.from() != null && dateRange.to() != null
                ? assignedEmpRepo.getInternalAuditorWorkload(
                    dateRange.from(), dateRange.to(), pmEmail, pageable)
                : assignedEmpRepo.getInternalAuditorWorkload(pmEmail, pageable));

    if (sort != null && sort.isSorted()) {
      for (Sort.Order order : sort) {
        String prop = order.getProperty();
        Comparator<InternalAuditorWorkload> comp =
            switch (prop) {
              case "name" ->
                  Comparator.comparing(
                      e -> e.name() != null ? e.name() : "", String.CASE_INSENSITIVE_ORDER);
              case "today" -> Comparator.comparing(e -> e.today() != null ? e.today() : 0L);
              case "assigned" ->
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

  public List<InternalAuditorWorkload> getWorkload(Sort sort) {
    return getWorkload(sort, null);
  }

  public List<InternalAuditorWorkload> getWorkload() {
    return getWorkload(null, null);
  }
}
