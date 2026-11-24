package com.adjectus.auditops.brand;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.client.Client;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "brands")
public class Brand {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;

  @ManyToOne
  @JoinColumn(name = "client_id")
  @JsonIgnoreProperties("brands")
  private Client client;

  @OneToMany(mappedBy = "brand", cascade = CascadeType.ALL, orphanRemoval = true)
  @JsonIgnoreProperties("brand")
  private List<BrandCommercialHistory> commercialHistories = new ArrayList<>();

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
  private java.time.LocalDateTime commercialCreatedAt;

  public Brand(Long id, String name, Client client) {
    this.id = id;
    this.name = name;
    this.client = client;
  }
}
