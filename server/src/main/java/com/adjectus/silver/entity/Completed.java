package com.adjectus.silver.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "completed")
public class Completed {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate date;
  private Integer stockQty;
  private Integer stockValue;
  private String notes;
  private String signOffCopyUrl;

  @ManyToOne
  @JoinColumn(name = "employee_id")
  @JsonIgnoreProperties({"password", "hibernateLazyInitializer", "handler"})
  private Employee employee;

  public Completed(Long id, LocalDate date, Integer stockQty, Integer stockValue) {
    this(id, date, stockQty, stockValue, null, null, null);
  }

  public Completed(Long id, LocalDate date, Integer stockQty, Integer stockValue, String notes) {
    this(id, date, stockQty, stockValue, notes, null, null);
  }
}
