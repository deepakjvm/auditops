package com.adjectus.auditops.projectmanager;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorService;
import com.adjectus.auditops.projectmanager.dto.ProjectManagerResponse;

@Service
@RequiredArgsConstructor
public class ProjectManagerService {
  private final ProjectMgrRepository repo;
  private final ObjectProvider<InternalAuditorService> internalAuditorServiceProvider;
  private final AuditRepository auditRepo;

  public boolean hasOngoingAudits(Long pmId) {
    return auditRepo != null && pmId != null && auditRepo.hasOngoingAuditsForProjectManager(pmId);
  }

  public Set<Long> getProjectManagerIdsWithOngoingAudits() {
    return auditRepo != null
        ? new HashSet<>(auditRepo.findProjectManagerIdsWithOngoingAudits())
        : Collections.emptySet();
  }

  public ProjectManagerResponse toResponse(ProjectManager pm) {
    if (pm == null) return null;
    return ProjectManagerResponse.from(pm, hasOngoingAudits(pm.getId()));
  }

  public ProjectManagerResponse toResponse(ProjectManager pm, Set<Long> ongoingSet) {
    if (pm == null) return null;
    return ProjectManagerResponse.from(pm, ongoingSet != null && ongoingSet.contains(pm.getId()));
  }

  public List<ProjectManagerResponse> toResponses(List<ProjectManager> pms) {
    if (pms == null || pms.isEmpty()) return Collections.emptyList();
    Set<Long> ongoingSet = getProjectManagerIdsWithOngoingAudits();
    return pms.stream().map(pm -> toResponse(pm, ongoingSet)).toList();
  }

  public Page<ProjectManager> getAll(Pageable pageable) {
    return getAll(null, pageable);
  }

  public Page<ProjectManager> getAll(Boolean active, Pageable pageable) {
    if (active == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll((root, query, cb) -> cb.equal(root.get("active"), active), pageable);
  }

  public Page<ProjectManager> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, pageable);
  }

  public Page<ProjectManager> getAllWithFilter(String q, Boolean active, Pageable pageable) {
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
            Predicate email = cb.like(cb.lower(root.get("email")), search);
            predicates.add(cb.or(name, phone, code, email));
          }
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          return cb.and(predicates.toArray(new Predicate[0]));
        },
        pageable);
  }

  public Optional<ProjectManager> getOne(long id) {
    return repo.findById(id);
  }

  public List<ProjectManager> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public ProjectManager create(ProjectManager pm) {
    ProjectManager saved = repo.save(pm);
    internalAuditorServiceProvider.ifAvailable(InternalAuditorService::syncProjectManagers);
    return saved;
  }

  public ProjectManager update(ProjectManager pm) {
    ProjectManager saved = repo.save(pm);
    internalAuditorServiceProvider.ifAvailable(InternalAuditorService::syncProjectManagers);
    return saved;
  }

  public void delete(ProjectManager pm) {
    repo.delete(pm);
    internalAuditorServiceProvider.ifAvailable(InternalAuditorService::syncProjectManagers);
  }
}
