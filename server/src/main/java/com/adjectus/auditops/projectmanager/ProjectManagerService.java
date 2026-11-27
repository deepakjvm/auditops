package com.adjectus.auditops.projectmanager;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorService;

@Service
@RequiredArgsConstructor
public class ProjectManagerService {
  private final ProjectMgrRepository repo;
  private final ObjectProvider<InternalAuditorService> internalAuditorServiceProvider;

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
