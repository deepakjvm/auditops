package com.adjectus.auditops.brand;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommercialRepository extends JpaRepository<Commercial, Long> {
  List<Commercial> findByBrandId(Long brandId, Sort sort);
  List<Commercial> findByBrandIdAndIdNot(Long brandId, Long currentCommercialId, Sort sort);
  long countByCommercialAgreementUrlAndBrandIdNot(String commercialAgreementUrl, Long brandId);
  long countByCommercialAgreementUrlAndIdNot(String commercialAgreementUrl, Long id);
}
