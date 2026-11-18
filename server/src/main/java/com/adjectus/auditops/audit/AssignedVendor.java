package com.adjectus.auditops.audit;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
import com.adjectus.auditops.vendor.Vendor;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "assigned_vendors")
public class AssignedVendor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "audit_id")
  private Audit audit;

  @ManyToOne
  @JoinColumn(name = "vendor_id")
  private Vendor vendor;

  @jakarta.persistence.Column(name = "fee")
  private Integer fee;

  @jakarta.persistence.Column(name = "day_fee")
  private Integer dayFee;

  @jakarta.persistence.Column(name = "night_fee")
  private Integer nightFee;

  public AssignedVendor(Long id, Audit audit, Vendor vendor) {
    this(id, audit, vendor, null, null, null);
  }

  public AssignedVendor(Long id, Audit audit, Vendor vendor, Integer fee) {
    this(id, audit, vendor, fee, fee, null);
  }
}
