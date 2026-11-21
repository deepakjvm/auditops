package com.adjectus.auditops.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.brand.Brand;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "clients")
public class Client {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String regionalBizMgr;
  private String rbmNum;

  private String createdByName;
  private String createdByEmail;

  @jakarta.persistence.Column(name = "active", nullable = false)
  private Boolean active = true;

  @jakarta.persistence.Transient
  @com.fasterxml.jackson.annotation.JsonProperty("hasOngoingAudits")
  private Boolean hasOngoingAudits = false;

  @OneToMany(
      mappedBy = "client",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.EAGER)
  @JsonIgnoreProperties("client")
  private List<Brand> brands = new ArrayList<>();

  public Client(Long id, String name, String regionalBizMgr, String rbmNum) {
    this.id = id;
    this.name = name;
    this.regionalBizMgr = regionalBizMgr;
    this.rbmNum = rbmNum;
    this.brands = new ArrayList<>();
  }
}
