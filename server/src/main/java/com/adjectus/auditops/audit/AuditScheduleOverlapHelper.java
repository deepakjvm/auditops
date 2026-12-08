package com.adjectus.auditops.audit;

import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.proforma.dto.AuditCellError;
import com.adjectus.auditops.vendor.Variable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Shared schedule-window builder and overlap validator used by direct assignment, audit import, and
 * audit update flows.
 */
final class AuditScheduleOverlapHelper {

  private AuditScheduleOverlapHelper() {}

  record ScheduleWindow(
      LocalDateTime start,
      LocalDateTime end,
      LocalDate startDate,
      LocalDate endDate,
      LocalTime timeFrom,
      LocalTime timeTo) {

    boolean overlaps(ScheduleWindow other) {
      return this.start.isBefore(other.end) && other.start.isBefore(this.end);
    }

    String conflictMessage(String auditorName) {
      if (endDate.equals(startDate)) {
        return "Auditor '"
            + auditorName
            + "' already has an audit assigned between "
            + timeFrom
            + " and "
            + timeTo
            + " on "
            + startDate
            + ".";
      }
      return "Auditor '"
          + auditorName
          + "' already has an audit assigned from "
          + startDate
          + " "
          + timeFrom
          + " to "
          + endDate
          + " "
          + timeTo
          + ".";
    }
  }

  record Entry(Long auditId, ScheduleWindow window) {}

  static Optional<ScheduleWindow> computeWindow(
      LocalDate auditDate, LocalDate endDate, LocalTime timeFrom, LocalTime timeTo) {
    if (auditDate == null || timeFrom == null || timeTo == null) {
      return Optional.empty();
    }
    LocalDate effectiveEndDate;
    if (endDate != null && endDate.isAfter(auditDate)) {
      effectiveEndDate = endDate;
    } else if (timeTo.isBefore(timeFrom)) {
      effectiveEndDate = auditDate.plusDays(1);
    } else {
      effectiveEndDate = auditDate;
    }
    return Optional.of(
        new ScheduleWindow(
            LocalDateTime.of(auditDate, timeFrom),
            LocalDateTime.of(effectiveEndDate, timeTo),
            auditDate,
            effectiveEndDate,
            timeFrom,
            timeTo));
  }

  static Optional<ScheduleWindow> fromAudit(Audit audit) {
    if (audit == null) {
      return Optional.empty();
    }
    return computeWindow(
        audit.getScheduledDate(), audit.getEndDate(), audit.getTimeFrom(), audit.getTimeTo());
  }

  static final class AssignmentIndex {
    private final Map<Long, List<Entry>> employeeEntries = new HashMap<>();
    private final Map<Long, List<Entry>> variableEntries = new HashMap<>();
    private final Map<Long, List<Entry>> freelancerEntries = new HashMap<>();

    static AssignmentIndex load(
        AssignedEmpRepository empRepo,
        AssignedAgentRepository agentRepo,
        AssignedFreelancerRepository flRepo,
        Set<Long> excludedAuditIds) {
      AssignmentIndex index = new AssignmentIndex();
      if (empRepo != null) {
        for (AssignedEmployee ae : empRepo.findByAuditCompletedIsNull()) {
          if (ae != null && ae.getEmployee() != null && ae.getEmployee().getId() != null) {
            index.addIfActive(index.employeeEntries, ae.getEmployee().getId(), ae.getAudit(), excludedAuditIds);
          }
        }
      }
      if (agentRepo != null) {
        for (AssignedAgent av : agentRepo.findByAuditCompletedIsNull()) {
          if (av != null && av.getVariable() != null && av.getVariable().getId() != null) {
            index.addIfActive(index.variableEntries, av.getVariable().getId(), av.getAudit(), excludedAuditIds);
          }
        }
      }
      if (flRepo != null) {
        for (AssignedFreelancer af : flRepo.findByAuditCompletedIsNull()) {
          if (af != null && af.getFreelancer() != null && af.getFreelancer().getId() != null) {
            index.addIfActive(index.freelancerEntries, af.getFreelancer().getId(), af.getAudit(), excludedAuditIds);
          }
        }
      }
      return index;
    }

    private void addIfActive(
        Map<Long, List<Entry>> bucket, Long entityId, Audit audit, Set<Long> excludedAuditIds) {
      if (audit == null || audit.getCompleted() != null || audit.getCancelled() != null) {
        return;
      }
      if (excludedAuditIds != null
          && audit.getId() != null
          && excludedAuditIds.contains(audit.getId())) {
        return;
      }
      fromAudit(audit).ifPresent(window -> bucket.computeIfAbsent(entityId, k -> new ArrayList<>()).add(new Entry(audit.getId(), window)));
    }

    void addAll(
        Long auditId,
        ScheduleWindow window,
        Collection<InternalAuditor> employees,
        Collection<Variable> variables,
        Collection<Freelancer> freelancers) {
      if (window == null) {
        return;
      }
      if (employees != null) {
        for (InternalAuditor emp : employees) {
          if (emp != null && emp.getId() != null) {
            employeeEntries.computeIfAbsent(emp.getId(), k -> new ArrayList<>()).add(new Entry(auditId, window));
          }
        }
      }
      if (variables != null) {
        for (Variable var : variables) {
          if (var != null && var.getId() != null) {
            variableEntries.computeIfAbsent(var.getId(), k -> new ArrayList<>()).add(new Entry(auditId, window));
          }
        }
      }
      if (freelancers != null) {
        for (Freelancer fl : freelancers) {
          if (fl != null && fl.getId() != null) {
            freelancerEntries.computeIfAbsent(fl.getId(), k -> new ArrayList<>()).add(new Entry(auditId, window));
          }
        }
      }
    }

    Optional<String> findEmployeeConflict(
        Long employeeId, String name, ScheduleWindow target, Set<Long> excludedAuditIds) {
      if (employeeId == null || target == null) return Optional.empty();
      return findConflict(employeeEntries.get(employeeId), name, target, excludedAuditIds);
    }

    Optional<String> findVariableConflict(
        Long variableId, String name, ScheduleWindow target, Set<Long> excludedAuditIds) {
      if (variableId == null || target == null) return Optional.empty();
      return findConflict(variableEntries.get(variableId), name, target, excludedAuditIds);
    }

    Optional<String> findFreelancerConflict(
        Long freelancerId, String name, ScheduleWindow target, Set<Long> excludedAuditIds) {
      if (freelancerId == null || target == null) return Optional.empty();
      return findConflict(freelancerEntries.get(freelancerId), name, target, excludedAuditIds);
    }
  }

  static Optional<String> findFirstConflict(
      AssignmentIndex index,
      ScheduleWindow targetWindow,
      Set<Long> excludedAuditIds,
      Collection<InternalAuditor> employees,
      Collection<Variable> variables,
      Collection<Freelancer> freelancers) {
    if (index == null || targetWindow == null) {
      return Optional.empty();
    }
    if (employees != null) {
      for (InternalAuditor emp : employees) {
        if (emp != null && emp.getId() != null) {
          Optional<String> msg =
              index.findEmployeeConflict(emp.getId(), emp.getName(), targetWindow, excludedAuditIds);
          if (msg.isPresent()) return msg;
        }
      }
    }
    if (freelancers != null) {
      for (Freelancer fl : freelancers) {
        if (fl != null && fl.getId() != null) {
          Optional<String> msg =
              index.findFreelancerConflict(fl.getId(), fl.getName(), targetWindow, excludedAuditIds);
          if (msg.isPresent()) return msg;
        }
      }
    }
    if (variables != null) {
      for (Variable v : variables) {
        if (v != null && v.getId() != null) {
          Optional<String> msg =
              index.findVariableConflict(v.getId(), v.getName(), targetWindow, excludedAuditIds);
          if (msg.isPresent()) return msg;
        }
      }
    }
    return Optional.empty();
  }

  static void recordCellConflictErrors(
      AssignmentIndex index,
      Long auditId,
      ScheduleWindow targetWindow,
      Collection<InternalAuditor> employees,
      Collection<Variable> variables,
      Collection<Freelancer> freelancers,
      int dataRowIndex,
      int displayRowNum,
      Map<String, String> rowErrors,
      List<AuditCellError> cellErrors) {
    Set<Long> excluded = auditId != null ? Set.of(auditId) : Set.of();
    if (employees != null) {
      for (InternalAuditor emp : employees) {
        if (emp == null || emp.getId() == null) continue;
        index
            .findEmployeeConflict(emp.getId(), emp.getName(), targetWindow, excluded)
            .ifPresent(
                msg -> {
                  rowErrors.putIfAbsent("internalTeam", msg);
                  cellErrors.add(
                      new AuditCellError(
                          dataRowIndex,
                          displayRowNum,
                          "internalTeam",
                          "Internal Team",
                          msg,
                          emp.getName()));
                });
      }
    }
    if (variables != null) {
      for (Variable v : variables) {
        if (v == null || v.getId() == null) continue;
        index
            .findVariableConflict(v.getId(), v.getName(), targetWindow, excluded)
            .ifPresent(
                msg -> {
                  rowErrors.putIfAbsent("vendorAgents", msg);
                  cellErrors.add(
                      new AuditCellError(
                          dataRowIndex,
                          displayRowNum,
                          "vendorAgents",
                          "Vendor Agents",
                          msg,
                          v.getName()));
                });
      }
    }
    if (freelancers != null) {
      for (Freelancer fl : freelancers) {
        if (fl == null || fl.getId() == null) continue;
        index
            .findFreelancerConflict(fl.getId(), fl.getName(), targetWindow, excluded)
            .ifPresent(
                msg -> {
                  rowErrors.putIfAbsent("freelancers", msg);
                  cellErrors.add(
                      new AuditCellError(
                          dataRowIndex,
                          displayRowNum,
                          "freelancers",
                          "Freelancers",
                          msg,
                          fl.getName()));
                });
      }
    }
  }

  private static Optional<String> findConflict(
      List<Entry> entries,
      String auditorName,
      ScheduleWindow targetWindow,
      Set<Long> excludedAuditIds) {
    if (entries == null || entries.isEmpty()) {
      return Optional.empty();
    }
    for (Entry entry : entries) {
      if (excludedAuditIds != null
          && entry.auditId() != null
          && excludedAuditIds.contains(entry.auditId())) {
        continue;
      }
      if (targetWindow.overlaps(entry.window())) {
        return Optional.of(entry.window().conflictMessage(auditorName));
      }
    }
    return Optional.empty();
  }
}
