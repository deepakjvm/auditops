package com.adjectus.silver.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.adjectus.silver.dto.PendingClientLi;
import com.adjectus.silver.entity.Audit;

public interface AuditRepository extends JpaRepository<Audit, Long>, JpaSpecificationExecutor<Audit> {
  List<Audit> findByIsPending(Boolean isPending);

  @Query("""
      Select new com.adjectus.silver.dto.PendingClientLi(
        a.client.id,
        a.client.name,
        a.client.regionalBizMgr,
        a.client.rbmNum,
        Count(a)
      )
      From Audit a
      Where a.isPending = True
      Group By a.client.id, a.client.name, a.client.regionalBizMgr, a.client.rbmNum
      """)
  Page<PendingClientLi> getPendingClientsLi(Pageable pageable);

  List<Audit> findByClientId(Long id);
  Page<Audit> findByClientId(Pageable pageable, Long id);
}
