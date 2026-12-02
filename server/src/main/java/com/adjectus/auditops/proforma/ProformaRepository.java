package com.adjectus.auditops.proforma;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.adjectus.auditops.proforma.dto.PiShow;

public interface ProformaRepository
    extends JpaRepository<ProformaInvoice, Long>, JpaSpecificationExecutor<ProformaInvoice> {
  List<ProformaInvoice> findByNumberContainingIgnoreCase(String query);

  boolean existsByNumber(String number);

  java.util.Optional<ProformaInvoice> findByNumber(String number);

  PiShow findProjectedById(Long id);

  long countByInvoiceDocumentUrl(String invoiceDocumentUrl);

  long countByPurchaseOrderDocumentUrl(String purchaseOrderDocumentUrl);
}
