package com.adjectus.silver.proforma;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.silver.auth.ProjectManager;

@AllArgsConstructor
@Entity
@Getter
@NoArgsConstructor
@Setter
@Table(name = "proforma_invoices")
public class ProformaInvoice {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String number;
  private Integer amount;
  private Integer gst;
  private LocalDate creationDate;

  @ManyToOne
  @JoinColumn(name = "project_manager_id")
  private ProjectManager projectManager;

  private String invoiceDocumentUrl;
  private String purchaseOrderDocumentUrl;
}
