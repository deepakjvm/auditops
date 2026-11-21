package com.adjectus.auditops.brand;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BrandCommercialHistoryRepository extends JpaRepository<BrandCommercialHistory, Long> {
  List<BrandCommercialHistory> findByBrandId(Long brandId, Sort sort);
}
