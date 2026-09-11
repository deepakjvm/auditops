package com.adjectus.silver.repository;

import com.adjectus.silver.dto.response.CityCount;
import com.adjectus.silver.dto.response.ClientListItem;
import com.adjectus.silver.dto.response.PiAuditLi;
import com.adjectus.silver.dto.response.ProformaClientLi;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.ProformaInvoice;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AuditRepository
    extends JpaRepository<Audit, Long>, JpaSpecificationExecutor<Audit> {
  @Query(
      """
        Select new com.adjectus.silver.dto.response.ProformaClientLi(a.store.brand.client.id,
          a.store.brand.client.name,
          Count(*),
          Sum(a.proforma.amount))
        From Audit a
        Group By a.store.brand.client.id, a.store.brand.client.name
      """)
  Page<ProformaClientLi> getProformaLis(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where a.scheduledDate Is Null And a.cancelled Is Null
      Group By
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """)
  Page<ClientListItem> getPendingClientLi(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where a.scheduledDate Is Not Null And a.vendor Is Null And Not Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      ) And a.cancelled Is Null
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """)
  Page<ClientListItem> getScheduledClientLi(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where a.scheduledDate > Current_date And (a.vendor Is Not Null Or Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      )) And a.cancelled Is Null
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """)
  Page<ClientListItem> getAllocatedClientLi(Pageable pageable);

  @Query(
      """
      Select new com.adjectus.silver.dto.response.ClientListItem(
        a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum,
        Count(*)
      )
      From Audit a
      Where a.completed Is Not Null
      Group By a.store.brand.client.id,
        a.store.brand.client.name,
        a.store.brand.client.regionalBizMgr,
        a.store.brand.client.rbmNum
      """)
  Page<ClientListItem> getCompletedClientLi(Pageable pageable);

  Page<Audit> findByStoreBrandClientId(Long id, Pageable pageable);

  @Query(
      """
        Select new com.adjectus.silver.dto.response.CityCount(
          a.store.city.id,
          a.store.city.name,
          Count(*) Filter (Where a.scheduledDate Is Null),
          Count(*) Filter (
            Where a.scheduledDate Is Not Null And a.vendor Is Null And ae.audit != a),
          Count(*) Filter (
            Where (a.vendor Is Not Null Or ae.audit = a) And a.scheduledDate > Current_date),
          Count(Distinct a.completed),
          Count(Distinct a)
        )
        From Audit a
        Join AssignedEmployee ae
        On ae.audit = a
        Where a.cancelled Is Null
        Group by a.store.city.id, a.store.city.name
        Order By Count(Distinct a.store.city) Desc
      """)
  List<CityCount> getAuditsByCity(Pageable pageable);

  List<Audit> findByProformaIn(List<ProformaInvoice> proformas);

  default Page<PiAuditLi> findBy(Specification<Audit> spec, Pageable pageable) {
    return findBy(spec, q -> q.as(PiAuditLi.class).page(pageable));
  }
}
