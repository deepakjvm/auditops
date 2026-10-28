package com.adjectus.auditops.internalauditor;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload;
import com.adjectus.auditops.security.SecurityUtils;

@Slf4j
@Service
public class InternalAuditorService {
  private final InternalAuditorRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final ProjectMgrRepository projectMgrRepo;

  @org.springframework.beans.factory.annotation.Autowired
  public InternalAuditorService(
      InternalAuditorRepository repo,
      AssignedEmpRepository assignedEmpRepository,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          ProjectMgrRepository projectMgrRepo) {
    this.repo = repo;
    this.assignedEmpRepo = assignedEmpRepository;
    this.projectMgrRepo = projectMgrRepo;
  }

  public InternalAuditorService(
      InternalAuditorRepository repo, AssignedEmpRepository assignedEmpRepository) {
    this(repo, assignedEmpRepository, null);
  }

  public synchronized InternalAuditor ensureInternalAuditorForPm(ProjectManager pm) {
    if (pm == null || pm.getEmail() == null || pm.getEmail().isBlank()) {
      return null;
    }
    String cleanEmail = pm.getEmail().trim().toLowerCase();
    InternalAuditor auditor = repo.findByEmailIgnoreCase(cleanEmail).orElse(null);
    if (auditor == null) {
      auditor = new InternalAuditor();
      auditor.setEmail(cleanEmail);
    }
    auditor.setName(pm.getName() != null && !pm.getName().isBlank() ? pm.getName() : "PM " + pm.getId());
    auditor.setEmployeeCode(
        pm.getEmployeeCode() != null && !pm.getEmployeeCode().isBlank()
            ? pm.getEmployeeCode()
            : ("PM" + String.format("%04d", pm.getId() != null ? pm.getId() : 0)));
    auditor.setPhoneNum(
        pm.getPhoneNum() != null && !pm.getPhoneNum().isBlank() ? pm.getPhoneNum() : "0000000000");
    if (pm.getPassword() != null && !pm.getPassword().isBlank()) {
      auditor.setPassword(pm.getPassword());
    }
    auditor.setRole("ROLE_AUDITOR");
    if (auditor.getLocation() == null || auditor.getLocation().isBlank()) {
      auditor.setLocation("Project Manager");
    }
    auditor.setActive(pm.getActive() != null ? pm.getActive() : true);
    if (pm.getAvatar() != null && !pm.getAvatar().isBlank()) {
      auditor.setAvatar(pm.getAvatar());
    }
    return repo.save(auditor);
  }

  public synchronized void syncProjectManagers() {
    if (projectMgrRepo == null) return;
    try {
      List<ProjectManager> pms = projectMgrRepo.findAll();
      for (ProjectManager pm : pms) {
        if (pm.getEmail() != null && !pm.getEmail().isBlank()) {
          Optional<InternalAuditor> existing = repo.findByEmailIgnoreCase(pm.getEmail().trim().toLowerCase());
          if (existing.isEmpty()) {
            ensureInternalAuditorForPm(pm);
          } else {
            InternalAuditor ia = existing.get();
            boolean changed = false;
            if (pm.getActive() != null && !pm.getActive().equals(ia.getActive())) {
              ia.setActive(pm.getActive());
              changed = true;
            }
            if (pm.getName() != null && !pm.getName().equals(ia.getName())) {
              ia.setName(pm.getName());
              changed = true;
            }
            if (changed) {
              repo.save(ia);
            }
          }
        }
      }
    } catch (Exception e) {
      log.warn("Failed to sync project managers as internal auditors", e);
    }
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onApplicationReady() {
    syncProjectManagers();
  }

  public Page<InternalAuditor> getAll(Pageable pageable) {
    return getAll(null, pageable);
  }

  public Page<InternalAuditor> getAll(Boolean active, Pageable pageable) {
    syncProjectManagers();
    if (active == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll((root, query, cb) -> cb.equal(root.get("active"), active), pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(String q, Boolean active, Pageable pageable) {
    syncProjectManagers();
    if ((q == null || q.isBlank()) && active == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          if (q != null && !q.isBlank()) {
            String search = "%" + q.trim().toLowerCase() + "%";
            Predicate name = cb.like(cb.lower(root.get("name")), search);
            Predicate phone = cb.like(cb.lower(root.get("phoneNum")), search);
            Predicate code = cb.like(cb.lower(root.get("employeeCode")), search);
            Predicate loc = cb.like(cb.lower(root.get("location")), search);
            Predicate email = cb.like(cb.lower(root.get("email")), search);
            predicates.add(cb.or(name, phone, code, loc, email));
          }
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          return cb.and(predicates.toArray(new Predicate[0]));
        },
        pageable);
  }

  public Optional<InternalAuditor> getOne(long id) {
    Optional<InternalAuditor> auditor = repo.findById(id);
    if (auditor.isEmpty() && projectMgrRepo != null) {
      auditor = projectMgrRepo.findById(id).map(this::ensureInternalAuditorForPm);
    }
    return auditor;
  }

  public List<InternalAuditor> getMany(List<Long> ids) {
    List<InternalAuditor> auditors = new ArrayList<>(repo.findByIdIn(ids));
    if (auditors.size() < ids.size() && projectMgrRepo != null) {
      Set<Long> foundIds = auditors.stream().map(InternalAuditor::getId).collect(Collectors.toSet());
      List<Long> missingIds = ids.stream().filter(id -> !foundIds.contains(id)).toList();
      List<ProjectManager> pms = projectMgrRepo.findByIdIn(missingIds);
      for (ProjectManager pm : pms) {
        InternalAuditor ia = ensureInternalAuditorForPm(pm);
        if (ia != null && !foundIds.contains(ia.getId())) {
          auditors.add(ia);
          foundIds.add(ia.getId());
        }
      }
    }
    return auditors;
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
