package com.adjectus.auditops.brand;

import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.ProjectManager;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(name = "commercials")
public class Commercial {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "brand_id")
  @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
  @JsonIgnoreProperties({"client", "currentCommercial"})
  private Brand brand;

  private String commercialAgreementUrl;
  private String commercialNo;
  private String commercialType;
  private Double fixedPrice;
  private Double fixedPriceMetro;
  private Double fixedPriceNonMetro;
  private Double perPieceMetro;
  private Double perPieceNonMetro;
  private Integer stockThreshold;
  private Double perAuditorPrice;
  private Double perAuditorPriceMetro;
  private Double perAuditorPriceNonMetro;

  @Column(name = "commercial_slabs", columnDefinition = "TEXT")
  private String commercialSlabs;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "created_by_pm_id")
  private ProjectManager createdByPm;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "created_by_bh_id")
  private BusinessHead createdByBh;

  private LocalDateTime commercialCreatedAt;
}
