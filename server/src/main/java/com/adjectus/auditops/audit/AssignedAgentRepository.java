package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.dto.VendorWorkload;

public interface AssignedAgentRepository extends JpaRepository<AssignedAgent, Long> {
  // get free variables to assign auditors
  List<AssignedAgent> findByVariableInAndAuditCompletedIsNull(List<Variable> variables);

  List<AssignedAgent> findByAuditCompletedIsNull();

  List<AssignedAgent> findByAudit(Audit audit);

  // for AuditService
  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"variable", "variable.vendor"})
  List<AssignedAgent> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  @Query(
      "SELECT COUNT(aa) > 0 FROM AssignedAgent aa WHERE aa.variable.id = :variableId AND aa.audit.completed IS NOT NULL")
  boolean hasCompletedAudits(@Param("variableId") Long variableId);

  @Query(
      "SELECT DISTINCT aa.variable.id FROM AssignedAgent aa WHERE aa.audit.completed IS NOT NULL")
  List<Long> findVariableIdsWithCompletedAudits();

  @Query(
      "SELECT COUNT(aa) > 0 FROM AssignedAgent aa WHERE aa.variable.vendor.id = :vendorId AND aa.audit.completed IS NOT NULL")
  boolean hasCompletedAuditsByVendorAgents(@Param("vendorId") Long vendorId);

  @Query(
      "SELECT DISTINCT aa.variable.vendor.id FROM AssignedAgent aa WHERE aa.audit.completed IS NOT NULL AND aa.variable.vendor IS NOT NULL")
  List<Long> findVendorIdsWithCompletedAudits();

  @Query(
      """
      Select new com.adjectus.auditops.vendor.dto.VendorWorkload(
        var.vendor.id,
        var.vendor.name,
        Count(Distinct a) Filter (Where a.completed Is Null),
        Count(Distinct aa.variable.id),
        Count(Distinct a) Filter (Where a.auditDate = Current_date),
        Count(Distinct a.completed),
        Count(Distinct a)
      )
      From Variable var
      Join AssignedAgent aa On aa.variable = var
      Join aa.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail)
      Group By var.vendor.id, var.vendor.name
      Order By Count(Distinct a) Desc
        """)
  List<VendorWorkload> getVendorWorkload(
      @Param("pmEmail") String pmEmail, Pageable pageable);

  default List<VendorWorkload> getVendorWorkload(Pageable pageable) {
    return getVendorWorkload((String) null, pageable);
  }

  @Query(
      """
      Select new com.adjectus.auditops.vendor.dto.VendorWorkload(
        var.vendor.id,
        var.vendor.name,
        Count(Distinct a) Filter (Where a.completed Is Null And a.auditDate Between :from And :to),
        Count(Distinct aa.variable.id),
        Count(Distinct a) Filter (Where a.auditDate = Current_date),
        Count(Distinct a.completed) Filter (Where a.auditDate Between :from And :to),
        Count(Distinct a) Filter (Where a.auditDate Between :from And :to)
      )
      From Variable var
      Join AssignedAgent aa On aa.variable = var
      Join aa.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail)
      Group By var.vendor.id, var.vendor.name
      Order By Count(Distinct a) Filter (Where a.auditDate Between :from And :to) Desc
        """)
  List<VendorWorkload> getVendorWorkload(
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default List<VendorWorkload> getVendorWorkload(
      LocalDate from, LocalDate to, Pageable pageable) {
    return getVendorWorkload(from, to, null, pageable);
  }
}
