package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.dto.VendorWorkload;

public interface AssignedVarRepository extends JpaRepository<AssignedVariable, Long> {
  // get free variables to assign auditors
  List<AssignedVariable> findByVariableInAndAuditCompletedIsNull(List<Variable> variables);

  List<AssignedVariable> findByAuditCompletedIsNull();

  List<AssignedVariable> findByAudit(Audit audit);

  // for AuditService
  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"variable", "variable.vendor"})
  List<AssignedVariable> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  @Query(
      "SELECT COUNT(av) > 0 FROM AssignedVariable av WHERE av.variable.id = :variableId AND av.audit.completed IS NOT NULL")
  boolean hasCompletedAudits(@Param("variableId") Long variableId);

  @Query(
      "SELECT DISTINCT av.variable.id FROM AssignedVariable av WHERE av.audit.completed IS NOT NULL")
  List<Long> findVariableIdsWithCompletedAudits();

  @Query(
      "SELECT COUNT(av) > 0 FROM AssignedVariable av WHERE av.variable.vendor.id = :vendorId AND av.audit.completed IS NOT NULL")
  boolean hasCompletedAuditsByVendorAgents(@Param("vendorId") Long vendorId);

  @Query(
      "SELECT DISTINCT av.variable.vendor.id FROM AssignedVariable av WHERE av.audit.completed IS NOT NULL AND av.variable.vendor IS NOT NULL")
  List<Long> findVendorIdsWithCompletedAudits();

  @Query(
      """
      Select new com.adjectus.auditops.vendor.dto.VendorWorkload(
        var.vendor.id,
        var.vendor.name,
        Count(Distinct a) Filter (Where a.completed Is Null),
        Count(Distinct av.variable.id),
        Count(Distinct a) Filter (Where a.scheduledDate = Current_date),
        Count(Distinct a.completed),
        Count(Distinct a)
      )
      From Variable var
      Join AssignedVariable av On av.variable = var
      Join av.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where (a.vendor = var.vendor Or a.vendor Is Null) And a.cancelled Is Null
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
        Count(Distinct a) Filter (Where a.completed Is Null And a.scheduledDate Between :from And :to),
        Count(Distinct av.variable.id),
        Count(Distinct a) Filter (Where a.scheduledDate = Current_date),
        Count(Distinct a.completed) Filter (Where a.scheduledDate Between :from And :to),
        Count(Distinct a) Filter (Where a.scheduledDate Between :from And :to)
      )
      From Variable var
      Join AssignedVariable av On av.variable = var
      Join av.audit a
      Left Join a.proforma pi
      Left Join pi.projectManager pm
      Where (a.vendor = var.vendor Or a.vendor Is Null) And a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = :pmEmail)
      Group By var.vendor.id, var.vendor.name
      Order By Count(Distinct a) Filter (Where a.scheduledDate Between :from And :to) Desc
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
