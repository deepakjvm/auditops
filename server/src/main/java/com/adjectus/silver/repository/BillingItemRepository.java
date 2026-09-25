package com.adjectus.silver.repository;

import com.adjectus.silver.entity.BillingItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingItemRepository extends JpaRepository<BillingItem, Long> {
  List<BillingItem> findByBillingRequestId(Long billingRequestId);
}
