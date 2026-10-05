package com.adjectus.silver.audit;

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
import com.adjectus.silver.city.dto.CityCount;
import com.adjectus.silver.client.dto.ClientCount;
import com.adjectus.silver.client.dto.ClientListItem;
import com.adjectus.silver.proforma.ProformaInvoice;
import com.adjectus.silver.proforma.dto.PiAuditLi;
import com.adjectus.silver.proforma.dto.ProformaClientLi;

public interface AuditRepository
    extends JpaRepository<Audit, Long>, JpaSpecificationExecutor<Audit> {
  @Query(
      value =
          """
        Select new com.adjectus.silver.proforma.dto.ProformaClientLi(a.store.brand.client.id,
          a.store.brand.client.name,
          Count(*),
          Sum(a.proforma.amount))
        From Audit a
        Where a.proforma Is Not Null
          And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        Group By a.store.brand.client.id, a.store.brand.client.name
      """,
      countQuery =
          """
        Select Count(Distinct a.store.brand.client.id)
        From Audit a
        Where a.proforma Is Not Null
          And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
      """)
  Page<ProformaClientLi> getProformaLis(@Param("clientQry") String clientQry, Pageable pageable);

  @Query(
      """
    Select Count(Distinct a.store.brand.client.id)
    From Audit a
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
  """)
  Long countProformaClients(@Param("clientQry") String clientQry);

  @Query(
      """
    Select Count(Distinct a.proforma.id)
    From Audit a
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
  """)
  Long countProformas(@Param("clientQry") String clientQry);

  @Query(
      """
    Select Count(a)
    From Audit a
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
  """)
  Long countProformaAudits(@Param("clientQry") String clientQry);

  @Query(
      """
    Select Coalesce(Sum(a.proforma.amount), 0)
    From Audit a
    Where a.proforma Is Not Null
      And (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
  """)
  Long sumProformaAmount(@Param("clientQry") String clientQry);

  @Query(
      value =
          """
      Select new com.adjectus.silver.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        AND a.scheduledDate IS NULL
        AND a.cancelled IS NULL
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
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        AND a.scheduledDate IS NULL
        AND a.cancelled IS NULL
      """)
  Page<ClientListItem> getPendingClientLi(@Param("clientQry") String clientQry, Pageable pageable);

  @Query(
      value =
          """
      Select new com.adjectus.silver.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*),
        Max(a.scheduledAt)
      )
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.scheduledDate > Current_date
        And a.vendor Is Null And Not Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        ) And a.cancelled Is Null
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
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.scheduledDate > Current_date
        And a.vendor Is Null And Not Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        ) And a.cancelled Is Null
      """)
  Page<ClientListItem> getScheduledClientLi(
      @Param("clientQry") String clientQry,
      @Param("tenMinutesAgo") LocalDateTime tenMinutesAgo,
      Pageable pageable);

  @Query(
      value =
          """
      Select new com.adjectus.silver.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*),
        Max(a.assignedAt)
      )
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And (a.vendor Is Not Null Or Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        )) And a.cancelled Is Null And a.completed Is Null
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
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And (a.vendor Is Not Null Or Exists (
          Select ae
          From AssignedEmployee ae
          Where ae.audit = a
        )) And a.cancelled Is Null And a.completed Is Null
      """)
  Page<ClientListItem> getAllocatedClientLi(
      @Param("clientQry") String clientQry,
      @Param("tenMinutesAgo") LocalDateTime tenMinutesAgo,
      Pageable pageable);

  @Query(
      value =
          """
      Select new com.adjectus.silver.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.completed Is Not Null
      """)
  Page<ClientListItem> getCompletedClientLi(
      @Param("clientQry") String clientQry, Pageable pageable);

  @Query(
      value =
          """
      Select new com.adjectus.silver.client.dto.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.cancelled Is Not Null
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """,
      countQuery =
          """
      Select Count(Distinct a.store.brand.client.id)
      From Audit a
      Where (:clientQry = '' Or Lower(a.store.brand.client.name) Like Lower(Concat('%', :clientQry, '%')))
        And a.cancelled Is Not Null
      """)
  Page<ClientListItem> getCancelledClientLi(
      @Param("clientQry") String clientQry, Pageable pageable);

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
      Group By ci.id, ci.name
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<CityCount> getAuditsByCity();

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
      Group By ci.id, ci.name
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<CityCount> getAuditsByCity(@Param("from") LocalDate from, @Param("to") LocalDate to);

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
      Group By c.id, c.name
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<ClientCount> getAuditsByClient();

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
      Group By c.id, c.name
      Order By Count(a.id) Desc
      """,
      nativeQuery = true)
  List<ClientCount> getAuditsByClient(@Param("from") LocalDate from, @Param("to") LocalDate to);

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

  default Page<PiAuditLi> findBy(Specification<Audit> spec, Pageable pageable) {
    return findBy(spec, q -> q.as(PiAuditLi.class).page(pageable));
  }
}
