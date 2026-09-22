package com.adjectus.silver.entity;

import jakarta.persistence.Embedded;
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
@Table(name = "employees")
public class Employee {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String phoneNum;
  private String email;
  private String password;
  private String role;
  private String avatar;
  private String designation;
  private String vehicle;

  @Embedded
  private Address address;

  public Employee(Long id, String name, String phoneNum) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.role = "ROLE_AUDITOR";
  }

  public Employee(
      Long id,
      String name,
      String phoneNum,
      String email,
      String designation,
      String vehicle) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.email = email;
    this.designation = designation;
    this.vehicle = vehicle;
    this.role = "ROLE_AUDITOR";
  }

  public Employee(
      Long id,
      String name,
      String phoneNum,
      String email,
      String designation,
      String vehicle,
      Address address) {
    this.id = id;
    this.name = name;
    this.phoneNum = phoneNum;
    this.email = email;
    this.designation = designation;
    this.vehicle = vehicle;
    this.address = address;
    this.role = "ROLE_AUDITOR";
  }
}
