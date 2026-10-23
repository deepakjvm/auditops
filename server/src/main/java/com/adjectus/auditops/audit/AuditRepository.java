package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.adjectus.auditops.city.dto.CityCount;
import com.adjectus.auditops.client.dto.ClientCount;
import com.adjectus.auditops.client.dto.ClientListItem;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.dto.PiAuditLi;
import com.adjectus.auditops.proforma.dto.ProformaClientLi;

public interface AuditRepository
    extends JpaRepository<Audit, Long>, JpaSpecificationExecutor<Audit> {
  @Query(
      value =
          """
        Select new com.adjectus.auditops.proforma.dto.ProformaClientLi(a.store.brand.client.id,
          a.store.brand.client.name,
          Count(*),
          Sum(a.proforma.amount))
        From Audit a
        Left Join a.proforma.projectManager pm
        Where a.proforma Is Not Null
          And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
          And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
        Group By a.store.brand.client.id, a.store.brand.client.name
      """,
      countQuery =
          """
        Select Count(Distinct a.store.brand.client.id)
        From Audit a
        Left Join a.proforma.projectManager pm
        Where a.proforma Is Not Null
          And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
          And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ProformaClientLi> getProformaLis(
      @Param("clientQry") String clientQry,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ProformaClientLi> getProformaLis(String clientQry, Pageable pageable) {
    return getProformaLis(clientQry, null, pageable);
  }

  @Query(
      """
    Select Count(Distinct a.store.brand.client.id)
    From Audit a
    Left Join a.proforma.projectManager pm
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
      And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
  """)
  Long countProformaClients(@Param("clientQry") String clientQry, @Param("pmEmail") String pmEmail);

  default Long countProformaClients(String clientQry) {
    return countProformaClients(clientQry, null);
  }

  @Query(
      """
    Select Count(Distinct a.proforma.id)
    From Audit a
    Left Join a.proforma.projectManager pm
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
      And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
  """)
  Long countProformas(@Param("clientQry") String clientQry, @Param("pmEmail") String pmEmail);

  default Long countProformas(String clientQry) {
    return countProformas(clientQry, null);
  }

  @Query(
      """
    Select Count(a)
    From Audit a
    Left Join a.proforma.projectManager pm
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
      And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
  """)
  Long countProformaAudits(@Param("clientQry") String clientQry, @Param("pmEmail") String pmEmail);

  default Long countProformaAudits(String clientQry) {
    return countProformaAudits(clientQry, null);
  }

  @Query(
      """
    Select Coalesce(Sum(a.proforma.amount), 0)
    From Audit a
    Left Join a.proforma.projectManager pm
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
      And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
  """)
  Long sumProformaAmount(@Param("clientQry") String clientQry, @Param("pmEmail") String pmEmail);

  default Long sumProformaAmount(String clientQry) {
    return sumProformaAmount(clientQry, null);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        AND a.scheduledDate IS NULL
        AND a.cancelled IS NULL
        AND (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        AND a.scheduledDate IS NULL
        AND a.cancelled IS NULL
        AND (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getPendingClientLi(
      @Param("clientQry") String clientQry,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getPendingClientLi(String clientQry, Pageable pageable) {
    return getPendingClientLi(clientQry, null, pageable);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*),
        Max(a.scheduledAt)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.scheduledDate > Current_date
        And a.vendor Is Null And Not Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        ) And a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      Order By
        Case When Max(a.scheduledAt) >= :tenMinutesAgo Then 0 Else 1 End Asc,
        Case When Max(a.scheduledAt) >= :tenMinutesAgo Then Max(a.scheduledAt) Else Null End Desc Nulls Last
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.scheduledDate > Current_date
        And a.vendor Is Null And Not Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        ) And a.cancelled Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getScheduledClientLi(
      @Param("clientQry") String clientQry,
      @Param("tenMinutesAgo") LocalDateTime tenMinutesAgo,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getScheduledClientLi(
      String clientQry, LocalDateTime tenMinutesAgo, Pageable pageable) {
    return getScheduledClientLi(clientQry, tenMinutesAgo, null, pageable);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*),
        Max(a.assignedAt)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And (a.vendor Is Not Null Or Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        )) And a.cancelled Is Null And a.completed Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      Order By
        Case When Max(a.assignedAt) >= :tenMinutesAgo Then 0 Else 1 End Asc,
        Case When Max(a.assignedAt) >= :tenMinutesAgo Then Max(a.assignedAt) Else Null End Desc Nulls Last
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And (a.vendor Is Not Null Or Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        )) And a.cancelled Is Null And a.completed Is Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getAllocatedClientLi(
      @Param("clientQry") String clientQry,
      @Param("tenMinutesAgo") LocalDateTime tenMinutesAgo,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getAllocatedClientLi(
      String clientQry, LocalDateTime tenMinutesAgo, Pageable pageable) {
    return getAllocatedClientLi(clientQry, tenMinutesAgo, null, pageable);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
        And (a.completed.status = 'APPROVED' Or (a.completed.status Is Null And a.completed.approvedAt Is Not Null))
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
        And (a.completed.status = 'APPROVED' Or (a.completed.status Is Null And a.completed.approvedAt Is Not Null))
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getCompletedClientLi(
      @Param("clientQry") String clientQry,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getCompletedClientLi(String clientQry, Pageable pageable) {
    return getCompletedClientLi(clientQry, null, pageable);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
        And (a.completed.status = 'IN_REVIEW' Or (a.completed.status Is Null And a.completed.approvedAt Is Null))
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
        And (a.completed.status = 'IN_REVIEW' Or (a.completed.status Is Null And a.completed.approvedAt Is Null))
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getInReviewClientLi(
      @Param("clientQry") String clientQry,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getInReviewClientLi(String clientQry, Pageable pageable) {
    return getInReviewClientLi(clientQry, null, pageable);
  }

  @Query(
      value =
          """
      Select new com.adjectus.auditops.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.cancelled Is Not Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Left Join a.proforma.projectManager pm
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.cancelled Is Not Null
        And (:pmEmail Is Null Or Lower(pm.email) = Lower(:pmEmail))
      """)
  Page<ClientListItem> getCancelledClientLi(
      @Param("clientQry") String clientQry,
      @Param("pmEmail") String pmEmail,
      Pageable pageable);

  default Page<ClientListItem> getCancelledClientLi(String clientQry, Pageable pageable) {
    return getCancelledClientLi(clientQry, null, pageable);
  }

  Page<Audit> findByStoreBrandClientId(Long id, Pageable pageable);

  @Query(
      value =
          """
      Select
        ci.id as id,
        ci.name as city,
        Count(a.id) Filter (Where a.scheduled_date Is Null And a.cancelled_id Is Null) As pending,
        Count(a.id) Filter (Where a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null) As scheduled,
        Count(a.id) Filter (Where a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null) As assigned,
        Count(a.id) Filter (Where a.completed_id Is Not Null) As completed,
        Count(a.id) As total
      From cities ci
      Left Join stores s On s.city_id = ci.id
      Left Join audits a On a.store_id = s.id
        And (CAST(:pmEmail AS text) Is Null Or Exists (
          Select 1 From proforma_invoices pi
          Join project_managers pm On pi.project_manager_id = pm.id
          Where pi.id = a.proforma_id And Lower(pm.email) = Lower(CAST(:pmEmail AS text))
        ))
      Group By ci.id, ci.name
      Having Count(a.id) > 0
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<CityCount> getAuditsByCity(@Param("pmEmail") String pmEmail);

  default List<CityCount> getAuditsByCity() {
    return getAuditsByCity(null);
  }

  @Query(
      value =
          """
      Select
        ci.id as id,
        ci.name as city,
        0 As pending,
        Count(a.id) Filter (Where a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As scheduled,
        Count(a.id) Filter (Where a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As assigned,
        Count(a.id) Filter (Where a.completed_id Is Not Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As completed,
        Count(a.id) Filter (Where
          (a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
          Or (a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
          Or (a.completed_id Is Not Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
        ) As total
      From cities ci
      Left Join stores s On s.city_id = ci.id
      Left Join audits a On a.store_id = s.id
        And (CAST(:pmEmail AS text) Is Null Or Exists (
          Select 1 From proforma_invoices pi
          Join project_managers pm On pi.project_manager_id = pm.id
          Where pi.id = a.proforma_id And Lower(pm.email) = Lower(CAST(:pmEmail AS text))
        ))
      Group By ci.id, ci.name
      Having Count(a.id) > 0
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<CityCount> getAuditsByCity(
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("pmEmail") String pmEmail);

  default List<CityCount> getAuditsByCity(LocalDate from, LocalDate to) {
    return getAuditsByCity(from, to, null);
  }

  @Query(
      value =
          """
      Select
        c.id as id,
        c.name as client,
        Count(a.id) Filter (Where a.scheduled_date Is Null And a.cancelled_id Is Null) As pending,
        Count(a.id) Filter (Where a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null) As scheduled,
        Count(a.id) Filter (Where a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null) As assigned,
        Count(a.id) Filter (Where a.completed_id Is Not Null) As completed,
        Count(a.id) As total
      From clients c
      Left Join brands b On b.client_id = c.id
      Left Join stores s On s.brand_id = b.id
      Left Join audits a On a.store_id = s.id
        And (CAST(:pmEmail AS text) Is Null Or Exists (
          Select 1 From proforma_invoices pi
          Join project_managers pm On pi.project_manager_id = pm.id
          Where pi.id = a.proforma_id And Lower(pm.email) = Lower(CAST(:pmEmail AS text))
        ))
      Group By c.id, c.name
      Having Count(a.id) > 0
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<ClientCount> getAuditsByClient(@Param("pmEmail") String pmEmail);

  default List<ClientCount> getAuditsByClient() {
    return getAuditsByClient(null);
  }

  @Query(
      value =
          """
      Select
        c.id as id,
        c.name as client,
        0 As pending,
        Count(a.id) Filter (Where a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As scheduled,
        Count(a.id) Filter (Where a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As assigned,
        Count(a.id) Filter (Where a.completed_id Is Not Null And (a.scheduled_date >= :from And a.scheduled_date <= :to)) As completed,
        Count(a.id) Filter (Where
          (a.scheduled_date Is Not Null And a.vendor_id Is Null And Not Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id) And a.cancelled_id Is Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
          Or (a.scheduled_date > Current_date And (a.vendor_id Is Not Null Or Exists (Select 1 From assigned_employees ae Where ae.audit_id = a.id)) And a.cancelled_id Is Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
          Or (a.completed_id Is Not Null And a.scheduled_date >= :from And a.scheduled_date <= :to)
        ) As total
      From clients c
      Left Join brands b On b.client_id = c.id
      Left Join stores s On s.brand_id = b.id
      Left Join audits a On a.store_id = s.id
        And (CAST(:pmEmail AS text) Is Null Or Exists (
          Select 1 From proforma_invoices pi
          Join project_managers pm On pi.project_manager_id = pm.id
          Where pi.id = a.proforma_id And Lower(pm.email) = Lower(CAST(:pmEmail AS text))
        ))
      Group By c.id, c.name
      Having Count(a.id) > 0
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<ClientCount> getAuditsByClient(
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("pmEmail") String pmEmail);

  default List<ClientCount> getAuditsByClient(LocalDate from, LocalDate to) {
    return getAuditsByClient(from, to, null);
  }

  List<Audit> findByProformaIn(List<ProformaInvoice> proformas);

  List<Audit> findByProforma(ProformaInvoice proforma);

  @Query(
      """
      SELECT a FROM Audit a
      WHERE a.completed IS NULL
        AND a.cancelled IS NULL
        AND a.scheduledDate IS NOT NULL
        AND a.scheduledDate <= :thresholdDate
        AND (a.vendor IS NOT NULL OR EXISTS (SELECT ae FROM AssignedEmployee ae WHERE ae.audit = a))
  """)
  List<Audit> findCriticalOverdueAssignedAudits(@Param("thresholdDate") LocalDate thresholdDate);

  List<Audit> findByCompletedIsNotNull();

  @Query(
      """
      SELECT COUNT(a) > 0 FROM Audit a
      WHERE a.completed IS NOT NULL
        AND (a.vendor.id = :vendorId OR EXISTS (
            SELECT 1 FROM AssignedVariable av WHERE av.audit = a AND av.variable.vendor.id = :vendorId
        ))
      """)
  boolean hasCompletedAuditsForVendor(@Param("vendorId") Long vendorId);

  @Query(
      """
      SELECT DISTINCT a.vendor.id FROM Audit a
      WHERE a.completed IS NOT NULL AND a.vendor IS NOT NULL
      """)
  List<Long> findVendorIdsWithDirectCompletedAudits();

  @Query(
      """
      SELECT a.vendor.id, MAX(COALESCE(c.date, a.scheduledDate))
      FROM Audit a
      LEFT JOIN a.completed c
      WHERE a.cancelled IS NULL AND a.vendor IS NOT NULL
      GROUP BY a.vendor.id
      """)
  List<Object[]> findLastUsedDateByDirectVendor();

  @Query(
      """
      SELECT av.variable.vendor.id, MAX(COALESCE(c.date, a.scheduledDate))
      FROM AssignedVariable av
      JOIN av.audit a
      LEFT JOIN a.completed c
      WHERE a.cancelled IS NULL AND av.variable.vendor IS NOT NULL
      GROUP BY av.variable.vendor.id
      """)
  List<Object[]> findLastUsedDateByAssignedVariableVendor();

  @Query(
      """
      SELECT avend.vendor.id, MAX(COALESCE(c.date, a.scheduledDate))
      FROM AssignedVendor avend
      JOIN avend.audit a
      LEFT JOIN a.completed c
      WHERE a.cancelled IS NULL AND avend.vendor IS NOT NULL
      GROUP BY avend.vendor.id
      """)
  List<Object[]> findLastUsedDateByAssignedVendor();

  @Query(
      """
      SELECT MAX(COALESCE(c.date, a.scheduledDate))
      FROM Audit a
      LEFT JOIN a.completed c
      WHERE a.cancelled IS NULL
        AND (a.vendor.id = :vendorId
          OR EXISTS (SELECT 1 FROM AssignedVariable av WHERE av.audit = a AND av.variable.vendor.id = :vendorId)
          OR EXISTS (SELECT 1 FROM AssignedVendor avend WHERE avend.audit = a AND avend.vendor.id = :vendorId))
      """)
  LocalDate findLastUsedDateForVendor(@Param("vendorId") Long vendorId);

  default Page<PiAuditLi> findBy(Specification<Audit> spec, Pageable pageable) {
    return findBy(spec, q -> q.as(PiAuditLi.class).page(pageable));
  }
}
