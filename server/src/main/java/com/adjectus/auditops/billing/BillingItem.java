package com.adjectus.auditops.billing;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "billing_items")
public class BillingItem {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "billing_request_id", nullable = false)
  @JsonIgnoreProperties({"items", "hibernateLazyInitializer", "handler"})
  private BillingRequest billingRequest;

  private String category;
  private String expenseType;
  private Integer amount;
  private Integer originalAmount;
  private String pmStatus;
  private Integer pmAmount;
  private String pmNotes;
  private String auditorNotes;
  private Boolean isDiscarded = false;
  private Boolean reAmounted = false;
  private LocalDate billDate;
  private String billNumber;
  private String description;
  private String fileUrl;
  private String fileName;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
