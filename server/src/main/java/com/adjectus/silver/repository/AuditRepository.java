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
        a.client.id,
        a.client.name,
        a.client.regionalBizMgr,
        a.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.scheduledDate Is Null
      Group By a.client.id, a.client.name, a.client.regionalBizMgr, a.client.rbmNum
      """)
  Page<PendingClientLi> getPendingClientsLi(Pageable pageable);

  @Query("""
      Select new com.adjectus.silver.dto.ScheduledClientLi(
        a.client.id,
        a.client.name,
        a.client.regionalBizMgr,
        a.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.scheduledDate Is Not Null And a.vendor Is Null And Not Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      )
      Group By a.client.id, a.client.name, a.client.regionalBizMgr, a.client.rbmNum
      """)
  Page<ScheduledClientLi> getScheduledClientsLi(Pageable pageable);

  @Query("""
      Select new com.adjectus.silver.dto.AllocatedClientLi(
        a.client.id,
        a.client.name,
        a.client.regionalBizMgr,
        a.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.scheduledDate > Current_date And (a.vendor Is Not Null Or Exists (
        Select ae
        From AssignedEmployee ae
        Where ae.audit = a
      ))
      Group By a.client.id, a.client.name, a.client.regionalBizMgr, a.client.rbmNum
      """)
  Page<AllocatedClientLi> getAllocatedClientsLi(Pageable pageable);

  Page<Audit> findByClientId(Long id, Pageable pageable);
}
