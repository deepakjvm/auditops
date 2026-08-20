package com.adjectus.silver.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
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
@Table(name = "audits")
public class Audit {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private LocalDate requestDate;
  private String status;

  @OneToOne
  @JoinColumn(name = "store_id")
  private Store store;
  @ManyToOne
  @JoinColumn(name = "vendor_id")
  private Vendor vendor;
  @OneToOne
  @JoinColumn(name = "ongoing_id")
  private Ongoing ongoing;
  @OneToOne
  @JoinColumn(name = "completed_id")
  private Completed completed;
  @OneToOne
  @JoinColumn(name = "cancelled_id")
  private Cancelled cancelled;
}
