package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.AuditManager;
import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.repository.AuditMgrRepository;

@Component
public class AuditMgrSeeder {
  private final AuditMgrRepository auditMgrRepo;

  public AuditMgrSeeder(AuditMgrRepository auditMgrRepository) {
    this.auditMgrRepo = auditMgrRepository;
  }

  public List<AuditManager> seed(List<ProjectManager> projectMgrs, List<Audit> audits) {
    List<AuditManager> auditMgrs = new ArrayList<>();

    for (int i = 0; i < 5; i++) {
      for (int j = 0; j < 100; j++) {
        AuditManager auditMgr = new AuditManager();
        auditMgr.setProjectManager(projectMgrs.get(i));
        auditMgr.setAudit(audits.get(i * 100 + j));
        auditMgrs.add(auditMgr);
      }
    }

    return auditMgrRepo.saveAll(auditMgrs);
  }
}
