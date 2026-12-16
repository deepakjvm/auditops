package com.adjectus.auditops.audit;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.Store;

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

  private LocalDate createdAt;

  private LocalDate auditDate;
  private LocalDate endDate;
  private LocalTime timeFrom;
  private LocalTime timeTo;
  private Integer stockQty;
  private Integer stockValue;
  private Integer physicalStockQty;
  private Double physicalStockValue;
  @Column(name = "is_metro", nullable = false)
  private Boolean isMetro;
  private String note;
  private LocalDateTime assignedAt;
  private String externalAccessToken;

  @PrePersist
  public void ensureDefaults() {
    if (this.externalAccessToken == null || this.externalAccessToken.isBlank()) {
      this.externalAccessToken = java.util.UUID.randomUUID().toString().replace("-", "");
    }
    if (this.createdAt == null) {
      this.createdAt = LocalDate.now();
    }
    if (this.isMetro == null) {
      this.isMetro = false;
    }
  }

  /**
   * Parses a user-supplied Metro / Non-Metro classification label into a Boolean.
   * Returns {@code null} for null or blank inputs, and throws {@link IllegalArgumentException}
   * if the non-blank input is not a recognized Metro or Non-Metro value.
   */
  public static Boolean parseMetroLabel(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String normalized =
        raw.trim()
            .toLowerCase(java.util.Locale.ROOT)
            .replaceAll("[\\s\\-_]+", "");
    return switch (normalized) {
      case "metro" -> Boolean.TRUE;
      case "nonmetro" -> Boolean.FALSE;
      default ->
          throw new IllegalArgumentException(
              "Invalid Metro/Non-Metro value '"
                  + raw.trim()
                  + "'. Expected 'Metro' or 'Non-Metro'.");
    };
  }

  /**
   * Formats an audit's {@code isMetro} flag as {@code "Metro"} or {@code "Non-Metro"}.
   */
  public static String formatMetroLabel(Boolean isMetro) {
    return Boolean.TRUE.equals(isMetro) ? "Metro" : "Non-Metro";
  }

  @OneToOne
  @JoinColumn(name = "store_id", unique = true)
  private Store store;

  @OneToOne
  @JoinColumn(name = "hotel_id", unique = true)
  private Hotel hotel;

  @ManyToOne
  @JoinColumn(name = "proforma_id")
  private ProformaInvoice proforma;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "commercial_id")
  @JsonIgnoreProperties({"brand"})
  private Commercial commercial;

  @OneToOne(cascade = CascadeType.ALL)
  @JoinColumn(name = "completed_id")
  private Completed completed;

  @OneToOne(cascade = CascadeType.ALL)
  @JoinColumn(name = "cancelled_id")
  private Cancelled cancelled;

  @OneToOne(mappedBy = "audit", fetch = jakarta.persistence.FetchType.LAZY)
  @JsonIgnoreProperties({"audit", "hibernateLazyInitializer", "handler"}) private BillingRequest billingRequest;

  @OneToMany(
      mappedBy = "audit",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  @com.fasterxml.jackson.annotation.JsonIgnore
  private List<AuditRescheduling> reschedulings = new ArrayList<>();

  @org.hibernate.annotations.Formula("(SELECT COUNT(*) FROM audit_reschedulings ar WHERE ar.audit_id = id)")
  private Integer rescheduledCount;

  @org.hibernate.annotations.Formula(
      "((SELECT COUNT(*) FROM assigned_employees ae WHERE ae.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_freelancers af WHERE af.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_agents aa WHERE aa.audit_id = id))")
  private Integer assignedCount;

  @org.hibernate.annotations.Formula(
      "((SELECT COUNT(*) FROM assigned_employees ae WHERE ae.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_freelancers af WHERE af.audit_id = id) + "
          + "(SELECT COUNT(*) FROM assigned_agents aa WHERE aa.audit_id = id))")
  private Integer mandaysFormula;

  @com.fasterxml.jackson.annotation.JsonProperty("projectManagerName")
  public String getProjectManagerName() {
    if (proforma != null && proforma.getProjectManager() != null) {
      String name = proforma.getProjectManager().getName();
      if (name != null && !name.isBlank()) {
        return name;
      }
      return proforma.getProjectManager().getEmail();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("mandays")
  public Integer getMandays() {
    return mandaysFormula != null ? mandaysFormula : 0;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("isRescheduled")
  public boolean isRescheduled() {
    return rescheduledCount != null && rescheduledCount > 0;
  }

  @com.fasterxml.jackson.annotation.JsonProperty("status")
  public String getStatus() {
    boolean isAssigned =
        this.assignedAt != null
            || (this.assignedCount != null && this.assignedCount > 0);
    return resolveStatus(LocalDate.now(), LocalTime.now(), isAssigned);
  }

  /**
   * Checks whether this audit uses a night-shift schedule (either timeTo before timeFrom, or store shift).
   */
  public boolean isNightShiftAudit() {
    return (this.timeFrom != null && this.timeTo != null)
        ? this.timeTo.isBefore(this.timeFrom)
        : (this.store != null && this.store.getShift() == Shift.NIGHT_SHIFT);
  }

  /**
   * Determines whether the scheduled window for this audit is active at the given date and time.
   * For multi-day audits (endDate after auditDate), timeFrom applies on auditDate, intermediate days
   * run all day, and timeTo applies on endDate.
   */
  public boolean isCurrentlyRunningAt(LocalDate today, LocalTime now) {
    if (this.auditDate == null) {
      return false;
    }

    if (this.endDate != null && this.endDate.isAfter(this.auditDate)) {
      if (today.isEqual(this.auditDate)) {
        return this.timeFrom == null || !now.isBefore(this.timeFrom);
      }
      if (today.isAfter(this.auditDate) && today.isBefore(this.endDate)) {
        return true;
      }
      if (today.isEqual(this.endDate)) {
        return this.timeTo == null || now.isBefore(this.timeTo);
      }
      return false;
    }

    boolean isNightShift = isNightShiftAudit();
    if (this.auditDate.isEqual(today)) {
      if (this.timeFrom != null && this.timeTo != null) {
        return isNightShift
            ? !now.isBefore(this.timeFrom)
            : (!now.isBefore(this.timeFrom) && now.isBefore(this.timeTo));
      }
      if (this.timeTo != null) {
        return now.isBefore(this.timeTo);
      }
      if (this.timeFrom != null) {
        return !now.isBefore(this.timeFrom);
      }
      return true;
    }

    if (isNightShift && this.auditDate.isEqual(today.minusDays(1))) {
      return this.timeTo != null && now.isBefore(this.timeTo);
    }

    return false;
  }

  /**
   * Computes the audit's status at the supplied date/time given whether auditors are assigned.
   */
  public String resolveStatus(LocalDate today, LocalTime now, boolean isAssigned) {
    if (this.cancelled != null) {
      return "cancelled";
    }
    if (this.completed != null) {
      if ("APPROVED".equalsIgnoreCase(this.completed.getStatus())
          && this.completed.getApprovedAt() != null) {
        return "completed";
      }
      if ("IN_REVIEW".equalsIgnoreCase(this.completed.getStatus())
          || "REJECTED".equalsIgnoreCase(this.completed.getStatus())) {
        return "in_review";
      }
    }

    if (this.auditDate != null) {
      boolean isCurrentlyRunning = isCurrentlyRunningAt(today, now);

      if (isAssigned) {
        return isCurrentlyRunning ? "running" : "pending";
      }

      if (isCurrentlyRunning) {
        return "unassigned";
      }

      if (this.endDate != null && this.endDate.isAfter(this.auditDate)) {
        if (today.isAfter(this.endDate)
            || (today.isEqual(this.endDate)
                && this.timeTo != null
                && !now.isBefore(this.timeTo))) {
          return "missed";
        }
        return "unassigned";
      }

      boolean isNightShift = isNightShiftAudit();
      if (this.auditDate.isBefore(today)) {
        if (isNightShift && this.auditDate.isEqual(today.minusDays(1))) {
          if (this.timeTo != null && !now.isBefore(this.timeTo)) {
            return "missed";
          }
        } else {
          return "missed";
        }
      } else if (this.auditDate.isEqual(today)) {
        if (this.timeTo != null && !isNightShift && !now.isBefore(this.timeTo)) {
          return "missed";
        }
      }
      return "unassigned";
    }

    if (isAssigned) {
      return "pending";
    }
    return "unscheduled";
  }

  public LocalDate getScheduledDate() {
    return this.auditDate;
  }

  public void setScheduledDate(LocalDate scheduledDate) {
    this.auditDate = scheduledDate;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public City getEffectiveCity() {
    if (this.store != null && this.store.getCity() != null) {
      return this.store.getCity();
    }
    if (this.hotel != null && this.hotel.getAddress() != null) {
      return this.hotel.getAddress().getCity();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectiveLocationName() {
    if (this.store != null) {
      return this.store.getName();
    }
    if (this.hotel != null) {
      if (this.hotel.getOyoName() != null && !this.hotel.getOyoName().isBlank()) {
        return this.hotel.getOyoName();
      }
      return this.hotel.getName();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectiveLocationCode() {
    if (this.store != null) {
      return this.store.getCode();
    }
    if (this.hotel != null) {
      return this.hotel.getCode();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectiveClientName() {
    if (this.store != null
        && this.store.getBrand() != null
        && this.store.getBrand().getClient() != null) {
      return this.store.getBrand().getClient().getName();
    }
    if (this.hotel != null) {
      return "Oyo";
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectiveBrandName() {
    if (this.store != null && this.store.getBrand() != null) {
      return this.store.getBrand().getName();
    }
    if (this.hotel != null) {
      return "Oyo";
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectiveAddressText() {
    if (this.store != null) {
      return this.store.getAddress();
    }
    if (this.hotel != null && this.hotel.getAddress() != null) {
      return this.hotel.getAddress().getFullAddress();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public Commercial getEffectiveCommercial() {
    if (this.commercial != null) {
      return this.commercial;
    }
    if (this.store != null && this.store.getBrand() != null) {
      return this.store.getBrand().getCurrentCommercial();
    }
    return null;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getEffectivePhoneNum() {
    if (this.store != null) {
      return this.store.getPhoneNum();
    }
    if (this.hotel != null) {
      return this.hotel.getPhone();
    }
    return null;
  }
}
