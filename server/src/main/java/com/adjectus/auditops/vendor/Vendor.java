package com.adjectus.auditops.vendor;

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

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "vendors")
public class Vendor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;
  private String agreementUrl;
  private String commercialUrl;

  @OneToMany(
      mappedBy = "vendor",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.EAGER)
  @JsonIgnoreProperties("vendor")
  private List<Variable> variables = new ArrayList<>();

  public Vendor(Long id, String name) {
    this.id = id;
    this.name = name;
    this.variables = new ArrayList<>();
  }

  public Vendor(Long id, String name, String phoneNum) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.variables = new ArrayList<>();
  }

  public Vendor(Long id, String name, List<Variable> variables) {
    this.id = id;
    this.name = name;
    this.variables = variables != null ? variables : new ArrayList<>();
  }
}
