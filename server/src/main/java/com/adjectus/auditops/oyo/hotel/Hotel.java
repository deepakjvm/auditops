package com.adjectus.auditops.oyo.hotel;

import com.adjectus.auditops.oyo.address.Address;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "hotels")
@JsonIgnoreProperties(ignoreUnknown = true, value = {"hibernateLazyInitializer", "handler"})
public class Hotel {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String code;

  @Column(nullable = false)
  private String name;

  private String operator;

  @Column(name = "room_cnt")
  private Integer roomCnt;

  private String phone;

  @Column(columnDefinition = "TEXT")
  private String note;

  @Column(name = "created_at")
  private LocalDate createdAt;

  @Column(name = "external_access_token")
  private String externalAccessToken;

  @ManyToOne
  @JoinColumn(name = "address_id")
  private Address address;

  public String getExternalAccessToken() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    }
    return this.externalAccessToken;
  }

  public String regenerateExternalAccessToken() {
    this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    return this.externalAccessToken;
  }

  @PrePersist
  public void prePersist() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = UUID.randomUUID().toString().replace("-", "");
    }
    if (this.createdAt == null) {
      this.createdAt = LocalDate.now();
    }
  }
}
