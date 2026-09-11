package com.adjectus.silver.repository;

import com.adjectus.silver.dto.response.PiShow;
import com.adjectus.silver.entity.ProformaInvoice;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProformaRepository
    extends JpaRepository<ProformaInvoice, Long>, JpaSpecificationExecutor<ProformaInvoice> {
  List<ProformaInvoice> findByNumberContainingIgnoreCase(String query);

  PiShow findProjectedById(Long id);
}
