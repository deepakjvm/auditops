package com.adjectus.auditops.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.adjectus.auditops.vendor.Vendor;

@Repository
public interface AssignedVendorRepository extends JpaRepository<AssignedVendor, Long> {
  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"vendor"})
  List<AssignedVendor> findByAuditIn(List<Audit> audits);

  List<AssignedVendor> findByAudit(Audit audit);

  List<AssignedVendor> findByVendor(Vendor vendor);

  void deleteByAudit(Audit audit);
}
