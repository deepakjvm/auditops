package com.adjectus.silver.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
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

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "variables")
public class Variable {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;

  @ManyToOne
  @JoinColumn(name = "vendor_id")
  @JsonIgnoreProperties("variables")
  private Vendor vendor;

  @jakarta.persistence.Transient
  @JsonProperty("vendorId")
  public Long getVendorId() {
    return vendor != null ? vendor.getId() : null;
  }
}
