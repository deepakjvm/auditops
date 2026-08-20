package com.adjectus.silver.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.adjectus.silver.dto.PendingClientLi;
import com.adjectus.silver.dto.ScheduledClientLi;
import com.adjectus.silver.dto.AllocatedClientLi;
import com.adjectus.silver.entity.Audit;

public interface AuditRepository extends JpaRepository<Audit, Long>, JpaSpecificationExecutor<Audit> {
  @Query("""
      Select new com.adjectus.silver.dto.PendingClientLi(
        a.store.client.id,
        a.store.client.name,
        a.store.client.regionalBizMgr,
        a.store.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.ongoing Is Null
      Group By a.store.client.id, a.store.client.name, a.store.client.regionalBizMgr, a.store.client.rbmNum
      """)
  Page<PendingClientLi> getPendingClientsLi(Pageable pageable);

  @Query("""
      Select new com.adjectus.silver.dto.ScheduledClientLi(
        a.store.client.id,
        a.store.client.name,
        a.store.client.regionalBizMgr,
        a.store.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.ongoing Is Not Null And a.vendor Is Null And Not Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      )
      Group By a.store.client.id, a.store.client.name, a.store.client.regionalBizMgr, a.store.client.rbmNum
      """)
  Page<ScheduledClientLi> getScheduledClientsLi(Pageable pageable);

  @Query("""
      Select new com.adjectus.silver.dto.AllocatedClientLi(
        a.store.client.id,
        a.store.client.name,
        a.store.client.regionalBizMgr,
        a.store.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.status = 'Pending' And (a.vendor Is Not Null Or Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      ))
      Group By a.store.client.id, a.store.client.name, a.store.client.regionalBizMgr, a.store.client.rbmNum
      """)
  Page<AllocatedClientLi> getAllocatedClientsLi(Pageable pageable);

  Page<Audit> findByStoreClientId(Long id, Pageable pageable);
}
