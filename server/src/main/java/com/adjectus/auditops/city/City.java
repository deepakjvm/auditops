package com.adjectus.auditops.city;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "cities")
public class City {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String state;
  private String zone;
  private Boolean isMetro;
  private Boolean isState;

  public City(Long id, String name, String state, String zone, Boolean isMetro) {
    this.id = id;
    this.name = name;
    this.state = state;
    this.zone = zone;
    this.isMetro = isMetro;
    this.isState = false;
  }
}
