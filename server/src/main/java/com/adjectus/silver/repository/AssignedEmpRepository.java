package com.adjectus.silver.repository;

import com.adjectus.silver.dto.response.EmployeeWorkload;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssignedEmpRepository extends JpaRepository<AssignedEmployee, Long> {
  // ScheduledService
  List<AssignedEmployee> findByAuditCompletedIsNull();

  AssignedEmployee findByAuditId(Long id);

  // AllocatedService
  List<AssignedEmployee> findByAuditIdIn(List<Long> id);

  // AuditService
  List<AssignedEmployee> findByAuditIn(List<Audit> audits);

  void deleteByAudit(Audit audit);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.EmployeeWorkload(
        ae.employee.id,
        ae.employee.name,
        Count(*) Filter (Where ae.audit.scheduledDate = Current_date),
        Count(*) Filter (Where ae.audit.scheduledDate > Current_date),
        Count(*) Filter (Where ae.audit.completed Is Not Null),
        Count(*)
      )
      From AssignedEmployee ae
      Where ae.audit.cancelled Is Null
      Group By ae.employee.id, ae.employee.name
      Order By Count(*) Desc
        """)
  List<EmployeeWorkload> getEmployeeWorkload(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.EmployeeWorkload(
        ae.employee.id,
        ae.employee.name,
        Count(*) Filter (Where ae.audit.scheduledDate = Current_date),
        Count(*) Filter (Where ae.audit.scheduledDate Between :from And :to),
        Count(*) Filter (Where ae.audit.completed Is Not Null And ae.audit.scheduledDate Between :from And :to),
        Count(*) Filter (Where ae.audit.scheduledDate Between :from And :to)
      )
      From AssignedEmployee ae
      Where ae.audit.cancelled Is Null
      Group By ae.employee.id, ae.employee.name
      Order By Count(*) Filter (Where ae.audit.scheduledDate Between :from And :to) Desc
        """)
  List<EmployeeWorkload> getEmployeeWorkload(
      @Param("from") LocalDate from, @Param("to") LocalDate to, Pageable pageable);
}
