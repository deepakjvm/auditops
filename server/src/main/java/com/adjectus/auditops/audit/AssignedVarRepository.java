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
  List<AssignedVariable> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  @Query(
      """
      Select new com.adjectus.auditops.vendor.dto.VendorWorkload(
        var.vendor.id,
        var.vendor.name,
        Count(Distinct av.audit) Filter (Where av.audit.scheduledDate > Current_date),
        Count(Distinct av.variable.id),
        Count(Distinct av.audit) Filter (Where av.audit.scheduledDate = Current_date),
        Count(Distinct av.audit.completed),
        Count(Distinct av.audit)
      )
      From Variable var
      Join AssignedVariable av
      On av.variable = var
      Where av.audit.vendor = var.vendor And av.audit.cancelled Is Null
      Group By var.vendor.id, var.vendor.name
      Order By Count(Distinct av.audit) Desc
        """)
  List<VendorWorkload> getVendorWorkload(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.auditops.vendor.dto.VendorWorkload(
        var.vendor.id,
        var.vendor.name,
        Count(Distinct av.audit) Filter (Where av.audit.scheduledDate Between :from And :to),
        Count(Distinct av.variable.id),
        Count(Distinct av.audit) Filter (Where av.audit.scheduledDate = Current_date),
        Count(Distinct av.audit.completed) Filter (Where av.audit.scheduledDate Between :from And :to),
        Count(Distinct av.audit) Filter (Where av.audit.scheduledDate Between :from And :to)
      )
      From Variable var
      Join AssignedVariable av
      On av.variable = var
      Where av.audit.vendor = var.vendor And av.audit.cancelled Is Null
      Group By var.vendor.id, var.vendor.name
      Order By Count(Distinct av.audit) Filter (Where av.audit.scheduledDate Between :from And :to) Desc
        """)
  List<VendorWorkload> getVendorWorkload(
      @Param("from") LocalDate from, @Param("to") LocalDate to, Pageable pageable);
}
