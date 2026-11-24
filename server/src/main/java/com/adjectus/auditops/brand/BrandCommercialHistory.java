package com.adjectus.auditops.brand;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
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
@Table(name = "brand_commercial_histories")
public class BrandCommercialHistory {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "brand_id", nullable = false)
  @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
  @JsonIgnoreProperties({"client", "commercialAgreementUrl"})
  private Brand brand;

  private String commercialAgreementUrl;
  private String commercialNo;
  private String commercialType;
  private Double fixedPrice;
  private Double perPieceMetro;
  private Double perPieceNonMetro;
  private Integer stockThreshold;
  private Double perAuditorPrice;
  @jakarta.persistence.Column(name = "commercial_slabs", columnDefinition = "TEXT")
  private String commercialSlabs;

  private String commercialCreatedByName;
  private String commercialCreatedByEmail;
  private LocalDateTime commercialCreatedAt;

  private LocalDateTime archivedAt;
  private String archivedByName;
  private String archivedByEmail;
}
