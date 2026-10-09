package com.adjectus.auditops.billing;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingItemRepository extends JpaRepository<BillingItem, Long> {
  List<BillingItem> findByBillingRequestId(Long billingRequestId);
}
