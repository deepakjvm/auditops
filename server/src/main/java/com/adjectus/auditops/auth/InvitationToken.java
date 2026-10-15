package com.adjectus.auditops.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "invitation_tokens")
public class InvitationToken {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true)
  private String token;

  @Column(nullable = false)
  private String email;

  private String role;

  @Column(nullable = false)
  private String type = "SETUP";

  @Column(name = "expiry_date", nullable = false)
  private LocalDateTime expiryDate;

  @Column(nullable = false)
  private Boolean used = false;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt = LocalDateTime.now();

  @Column(name = "used_at")
  private LocalDateTime usedAt;

  public InvitationToken(String token, String email, String role, String type, LocalDateTime expiryDate) {
    this.token = token;
    this.email = email;
    this.role = role;
    this.type = type != null ? type : "SETUP";
    this.expiryDate = expiryDate;
    this.used = false;
    this.createdAt = LocalDateTime.now();
  }

  public InvitationToken(String token, String email, String role, LocalDateTime expiryDate) {
    this(token, email, role, "SETUP", expiryDate);
  }
}
