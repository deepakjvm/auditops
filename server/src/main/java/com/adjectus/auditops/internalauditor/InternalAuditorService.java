package com.adjectus.auditops.internalauditor;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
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
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorResponse;
import com.adjectus.auditops.internalauditor.dto.InternalAuditorWorkload;
import com.adjectus.auditops.security.SecurityUtils;

@Slf4j
@Service
public class InternalAuditorService {
  private final InternalAuditorRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final AuditRepository auditRepo;

  @org.springframework.beans.factory.annotation.Autowired
  public InternalAuditorService(
      InternalAuditorRepository repo,
      AssignedEmpRepository assignedEmpRepository,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          AuditRepository auditRepo) {
    this.repo = repo;
    this.assignedEmpRepo = assignedEmpRepository;
    this.projectMgrRepo = projectMgrRepo;
    this.auditRepo = auditRepo;
  }

  public InternalAuditorService(
      InternalAuditorRepository repo, AssignedEmpRepository assignedEmpRepository) {
    this(repo, assignedEmpRepository, null, null);
  }

  public boolean hasOngoingAudits(Long auditorId) {
    return auditRepo != null && auditorId != null && auditRepo.hasOngoingAuditsForInternalAuditor(auditorId);
  }

  public Set<Long> getInternalAuditorIdsWithOngoingAudits() {
    return auditRepo != null
        ? new HashSet<>(auditRepo.findInternalAuditorIdsWithOngoingAudits())
        : Collections.emptySet();
  }

  public InternalAuditorResponse toResponse(InternalAuditor ia) {
    if (ia == null) return null;
    return InternalAuditorResponse.from(ia, hasOngoingAudits(ia.getId()));
  }

  public InternalAuditorResponse toResponse(InternalAuditor ia, Set<Long> ongoingSet) {
    if (ia == null) return null;
    return InternalAuditorResponse.from(ia, ongoingSet != null && ongoingSet.contains(ia.getId()));
  }

  public List<InternalAuditorResponse> toResponses(List<InternalAuditor> list) {
    if (list == null || list.isEmpty()) return Collections.emptyList();
    Set<Long> ongoingSet = getInternalAuditorIdsWithOngoingAudits();
    return list.stream().map(ia -> toResponse(ia, ongoingSet)).toList();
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
    if (auditor.getLocation() == null || auditor.getLocation().isBlank()) {
      auditor.setLocation("Project Manager");
    }
    auditor.setActive(pm.getActive() != null ? pm.getActive() : true);
    auditor.setIsOyo(Boolean.TRUE.equals(pm.getIsOyo()));
    auditor.setIsProjectManager(true);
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
            if (pm.getIsOyo() != null && !pm.getIsOyo().equals(ia.getIsOyo())) {
              ia.setIsOyo(pm.getIsOyo());
              changed = true;
            }
            if (pm.getName() != null && !pm.getName().equals(ia.getName())) {
              ia.setName(pm.getName());
              changed = true;
            }
            if (!Boolean.TRUE.equals(ia.getIsProjectManager())) {
              ia.setIsProjectManager(true);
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
    return getAll(active, null, pageable);
  }

  public Page<InternalAuditor> getAll(Boolean active, Boolean isOyo, Pageable pageable) {
    return getAll(active, isOyo, false, pageable);
  }

  public Page<InternalAuditor> getAll(Boolean active, Boolean isOyo, Boolean includePms, Pageable pageable) {
    return repo.findAll(
        (root, query, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          if (Boolean.TRUE.equals(isOyo)) {
            predicates.add(cb.isTrue(root.get("isOyo")));
          } else if (Boolean.FALSE.equals(isOyo)) {
            predicates.add(cb.or(cb.isNull(root.get("isOyo")), cb.isFalse(root.get("isOyo"))));
          }
          if (!Boolean.TRUE.equals(includePms)) {
            predicates.add(cb.or(cb.isNull(root.get("isProjectManager")), cb.isFalse(root.get("isProjectManager"))));
          }
          return cb.and(predicates.toArray(new Predicate[0]));
        },
        pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, null, false, pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(String q, Boolean active, Pageable pageable) {
    return getAllWithFilter(q, active, null, false, pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(
      String q, Boolean active, Boolean isOyo, Pageable pageable) {
    return getAllWithFilter(q, active, isOyo, false, pageable);
  }

  public Page<InternalAuditor> getAllWithFilter(
      String q, Boolean active, Boolean isOyo, Boolean includePms, Pageable pageable) {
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
          if (Boolean.TRUE.equals(isOyo)) {
            predicates.add(cb.isTrue(root.get("isOyo")));
          } else if (Boolean.FALSE.equals(isOyo)) {
            predicates.add(cb.or(cb.isNull(root.get("isOyo")), cb.isFalse(root.get("isOyo"))));
          }
          if (!Boolean.TRUE.equals(includePms)) {
            predicates.add(cb.or(cb.isNull(root.get("isProjectManager")), cb.isFalse(root.get("isProjectManager"))));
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

  public List<InternalAuditorWorkload> getWorkload(Sort sort) {
    return getWorkload(sort, null);
  }

  public List<InternalAuditorWorkload> getWorkload() {
    return getWorkload(null, null);
  }

  public List<com.adjectus.auditops.internalauditor.dto.InternalAuditorGanttRow> getGanttData(
      java.time.LocalDate startDate,
      java.time.LocalDate endDate,
      Boolean isOyo,
      Long pmId) {
    // 1. Fetch internal auditors based on isOyo filter and active = true
    Sort sort = Sort.by("name").ascending();
    List<InternalAuditor> auditors;
    if (isOyo != null) {
      auditors = new ArrayList<>(repo.findByIsOyoAndActive(isOyo, true, sort));
    } else {
      auditors = new ArrayList<>(repo.findByActive(true, sort));
    }

    // Sort: All non-PM rows appear first, and all PM rows appear at the last (both sorted by name)
    auditors.sort(
        Comparator.comparing((InternalAuditor ia) -> Boolean.TRUE.equals(ia.getIsProjectManager()))
            .thenComparing(InternalAuditor::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
    );

    // 2. Fetch assignments touching [startDate, endDate]
    List<com.adjectus.auditops.audit.AssignedEmployee> assignments =
        assignedEmpRepo.findAssignmentsForGantt(startDate, endDate, isOyo, pmId);

    // Group by auditor ID
    java.util.Map<Long, List<com.adjectus.auditops.internalauditor.dto.GanttAssignmentItem>> assignmentsByAuditor =
        new java.util.HashMap<>();

    for (var ae : assignments) {
      if (ae.getInternalAuditor() == null || ae.getAudit() == null) continue;
      var a = ae.getAudit();
      if (a.getScheduledDate() == null) continue;

      int mandays = a.getMandays() != null ? a.getMandays() : 0;
      java.time.LocalDate auditStart = a.getScheduledDate();
      java.time.LocalDate auditEnd =
          (a.getEndDate() != null && !a.getEndDate().isBefore(auditStart))
              ? a.getEndDate()
              : auditStart;
      // Check overlap with [startDate, endDate]
      if (auditEnd.isBefore(startDate) || auditStart.isAfter(endDate)) {
        continue;
      }

      var s = a.getStore();
      var h = a.getHotel();
      String partyCode = h != null ? h.getCode() : (s != null ? s.getCode() : null);
      String partyName =
          h != null
              ? (h.getOyoName() != null && !h.getOyoName().isBlank() ? h.getOyoName() : h.getName())
              : (s != null ? s.getName() : null);
      String hotelName = h != null ? h.getName() : null;
      String operator = h != null ? h.getOperator() : null;
      String brandName =
          h != null ? "Oyo" : (s != null && s.getBrand() != null ? s.getBrand().getName() : null);
      String clientName =
          h != null
              ? "Oyo"
              : (s != null && s.getBrand() != null && s.getBrand().getClient() != null
                  ? s.getBrand().getClient().getName()
                  : null);
      var effectiveCity = a.getEffectiveCity();
      String cityName = effectiveCity != null ? effectiveCity.getName() : null;

      boolean auditIsOyo =
          h != null
              || (clientName != null && "oyo".equalsIgnoreCase(clientName))
              || (a.getProforma() != null
                  && a.getProforma().getProjectManager() != null
                  && Boolean.TRUE.equals(a.getProforma().getProjectManager().getIsOyo()));

      String shift = (s != null && s.getShift() != null) ? s.getShift().name() : "DAY";

      String status = a.getStatus();

      Long auditPmId =
          (a.getProforma() != null && a.getProforma().getProjectManager() != null)
              ? a.getProforma().getProjectManager().getId()
              : null;
      String auditPmEmail =
          (a.getProforma() != null && a.getProforma().getProjectManager() != null)
              ? a.getProforma().getProjectManager().getEmail()
              : null;
      String auditPmName =
          (a.getProforma() != null && a.getProforma().getProjectManager() != null)
              ? a.getProforma().getProjectManager().getName()
              : null;

      boolean canViewAudit = true;
      if (com.adjectus.auditops.security.SecurityUtils.isCurrentUserBusinessHead()) {
        canViewAudit = true;
      } else if (com.adjectus.auditops.security.SecurityUtils.isCurrentUserOyoPm()) {
        canViewAudit = auditIsOyo;
      } else if (com.adjectus.auditops.security.SecurityUtils.isCurrentUserPm()) {
        String currentEmail =
            com.adjectus.auditops.security.SecurityUtils.getCurrentUserEmail()
                .orElse("")
                .trim()
                .toLowerCase();
        boolean isPm = auditPmEmail != null && auditPmEmail.trim().equalsIgnoreCase(currentEmail);
        boolean isAssignedAuditor =
            ae.getInternalAuditor() != null
                && ae.getInternalAuditor().getEmail() != null
                && ae.getInternalAuditor().getEmail().trim().equalsIgnoreCase(currentEmail);
        canViewAudit = isPm || isAssignedAuditor;
      }

      var item = new com.adjectus.auditops.internalauditor.dto.GanttAssignmentItem(
          a.getId(),
          a.getScheduledDate(),
          mandays,
          a.getTimeFrom() != null ? a.getTimeFrom().toString() : null,
          a.getTimeTo() != null ? a.getTimeTo().toString() : null,
          shift,
          status,
          partyCode,
          partyName,
          hotelName,
          operator,
          brandName,
          clientName,
          cityName,
          auditIsOyo,
          auditPmId,
          auditPmEmail,
          auditPmName,
          canViewAudit
      );

      assignmentsByAuditor
          .computeIfAbsent(ae.getInternalAuditor().getId(), k -> new ArrayList<>())
          .add(item);
    }

    // 3. Construct rows
    List<com.adjectus.auditops.internalauditor.dto.InternalAuditorGanttRow> rows = new ArrayList<>();
    for (var ia : auditors) {
      List<com.adjectus.auditops.internalauditor.dto.GanttAssignmentItem> items =
          assignmentsByAuditor.getOrDefault(ia.getId(), List.of());
      rows.add(
          new com.adjectus.auditops.internalauditor.dto.InternalAuditorGanttRow(
              ia.getId(),
              ia.getName(),
              ia.getEmployeeCode(),
              ia.getPhoneNum(),
              ia.getEmail(),
              ia.getLocation(),
              ia.getVehicle(),
              ia.getIsOyo(),
              ia.getActive(),
              items,
              ia.getIsProjectManager()
          )
      );
    }
    return rows;
  }
}
