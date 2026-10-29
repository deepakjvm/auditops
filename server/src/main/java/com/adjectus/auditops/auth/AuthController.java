package com.adjectus.auditops.auth;

import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.auth.dto.AuthResponse;
import com.adjectus.auditops.auth.dto.InvitationVerifyResponse;
import com.adjectus.auditops.auth.dto.InviteRequest;
import com.adjectus.auditops.auth.dto.LoginRequest;
import com.adjectus.auditops.auth.dto.SetupPasswordRequest;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.security.JwtService;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final JwtService jwtService;
  private final BusinessHeadRepository businessHeadRepository;
  private final ProjectMgrRepository projectMgrRepository;
  private final InternalAuditorRepository internalAuditorRepository;
  private final VariableRepository variableRepository;
  private final UserDetailsService userDetailsService;
  private final InvitationService invitationService;

  @PostMapping("/login")
  public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
    String cleanEmail = request.email().toLowerCase().trim();
    try {
      authenticationManager.authenticate(
          new UsernamePasswordAuthenticationToken(cleanEmail, request.password()));
    } catch (org.springframework.security.authentication.DisabledException e) {
      log.warn("Login attempt for disabled/inactive account '{}'", cleanEmail);
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", "Your account is inactive. Please contact the Business Head."));
    } catch (Exception e) {
      log.warn("Failed login attempt for email '{}'", cleanEmail);
      if (invitationService.userExists(cleanEmail) && !invitationService.isPasswordSet(cleanEmail)) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(
                Map.of(
                    "message",
                    "You have not set up your password yet.",
                    "passwordNotSet",
                    true,
                    "email",
                    cleanEmail));
      }
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", "Invalid email or password"));
    }

    UserDetails userDetails = userDetailsService.loadUserByUsername(cleanEmail);

    // 1. Check Business Head
    var businessHeadOpt = businessHeadRepository.findByEmailIgnoreCase(cleanEmail);
    if (businessHeadOpt.isPresent()) {
      BusinessHead businessHead = businessHeadOpt.get();
      String role =
          businessHead.getRole() != null && !businessHead.getRole().isBlank()
              ? businessHead.getRole()
              : "ROLE_BUSINESS_HEAD";
      String token =
          jwtService.generateToken(
              userDetails,
              Map.of(
                  "id",
                  businessHead.getId(),
                  "name",
                  businessHead.getName() != null ? businessHead.getName() : "",
                  "role",
                  role));
      log.info("User '{}' logged in successfully as BUSINESS_HEAD (ID: {})", cleanEmail, businessHead.getId());
      return ResponseEntity.ok(
          new AuthResponse(
              token, businessHead.getId(), businessHead.getName(), businessHead.getEmail(), role, businessHead.getAvatar()));
    }

    // 2. Check Project Manager
    var pmOpt = projectMgrRepository.findByEmailIgnoreCase(cleanEmail);
    if (pmOpt.isPresent()) {
      ProjectManager pm = pmOpt.get();
      String role =
          pm.getRole() != null && !pm.getRole().isBlank() ? pm.getRole() : "ROLE_PROJECT_MANAGER";
      String token =
          jwtService.generateToken(
              userDetails,
              Map.of(
                  "id",
                  pm.getId(),
                  "name",
                  pm.getName() != null ? pm.getName() : "",
                  "role",
                  role));
      log.info("User '{}' logged in successfully as PROJECT_MANAGER (ID: {})", cleanEmail, pm.getId());
      return ResponseEntity.ok(
          new AuthResponse(
              token,
              pm.getId(),
              pm.getName(),
              pm.getEmail(),
              role,
              pm.getAvatar(),
              null,
              null,
              null,
              pm.getPhoneNum(),
              Boolean.TRUE.equals(pm.getIsOyo())));
    }

    // 3. Check Auditor (Internal Employee)
    var empOpt = internalAuditorRepository.findByEmailIgnoreCase(cleanEmail);
    if (empOpt.isEmpty() && "deepak.ia@adjectus.com".equalsIgnoreCase(cleanEmail)) {
      empOpt = internalAuditorRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com");
    }
    if (empOpt.isPresent()) {
      InternalAuditor emp = empOpt.get();
      String role =
          emp.getRole() != null && !emp.getRole().isBlank() ? emp.getRole() : "ROLE_AUDITOR";
      Map<String, Object> claims = new HashMap<>();
      claims.put("id", emp.getId());
      claims.put("name", emp.getName() != null ? emp.getName() : "");
      claims.put("role", role);
      claims.put("auditorType", "EMPLOYEE");
      String token = jwtService.generateToken(userDetails, claims);
      log.info("User '{}' logged in successfully as EMPLOYEE AUDITOR (ID: {})", cleanEmail, emp.getId());
      return ResponseEntity.ok(
          new AuthResponse(
              token,
              emp.getId(),
              emp.getName(),
              emp.getEmail(),
              role,
              null,
              "EMPLOYEE",
              null,
              null,
              emp.getPhoneNum()));
    }

    // 4. Check Auditor (Vendor Agent)
    var varOpt = variableRepository.findByEmailIgnoreCase(cleanEmail);
    if (varOpt.isPresent()) {
      Variable variable = varOpt.get();
      String role =
          variable.getRole() != null && !variable.getRole().isBlank()
              ? variable.getRole()
              : "ROLE_AUDITOR";
      Long vendorId = variable.getVendor() != null ? variable.getVendor().getId() : null;
      String vendorName = variable.getVendor() != null ? variable.getVendor().getName() : null;
      Map<String, Object> claims = new HashMap<>();
      claims.put("id", variable.getId());
      claims.put("name", variable.getName() != null ? variable.getName() : "");
      claims.put("role", role);
      claims.put("auditorType", "VARIABLE");
      if (vendorId != null) {
        claims.put("vendorId", vendorId);
      }
      String token = jwtService.generateToken(userDetails, claims);
      log.info(
          "User '{}' logged in successfully as VENDOR AGENT (ID: {}, Vendor ID: {})",
          cleanEmail,
          variable.getId(),
          vendorId);
      return ResponseEntity.ok(
          new AuthResponse(
              token,
              variable.getId(),
              variable.getName(),
              variable.getEmail(),
              role,
              variable.getAvatar(),
              "VARIABLE",
              vendorId,
              vendorName,
              variable.getPhoneNum()));
    }

    log.warn(
        "Login rejected: user '{}' authenticated credentials but has no matching profile entity in database",
        cleanEmail);
    throw new BadCredentialsException("User not found with email: " + cleanEmail);
  }

  @GetMapping("/me")
  public ResponseEntity<?> getCurrentUser(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName().toLowerCase().trim();

    var businessHeadOpt = businessHeadRepository.findByEmailIgnoreCase(email);
    if (businessHeadOpt.isPresent()) {
      BusinessHead businessHead = businessHeadOpt.get();
      return ResponseEntity.ok(
          new AuthResponse(
              null,
              businessHead.getId(),
              businessHead.getName(),
              businessHead.getEmail(),
              businessHead.getRole() != null && !businessHead.getRole().isBlank()
                  ? businessHead.getRole()
                  : "ROLE_BUSINESS_HEAD",
              businessHead.getAvatar()));
    }

    var pmOpt = projectMgrRepository.findByEmailIgnoreCase(email);
    if (pmOpt.isPresent()) {
      ProjectManager pm = pmOpt.get();
      return ResponseEntity.ok(
          new AuthResponse(
              null,
              pm.getId(),
              pm.getName(),
              pm.getEmail(),
              pm.getRole() != null && !pm.getRole().isBlank()
                  ? pm.getRole()
                  : "ROLE_PROJECT_MANAGER",
              pm.getAvatar()));
    }

    var empOpt = internalAuditorRepository.findByEmailIgnoreCase(email);
    if (empOpt.isEmpty() && "deepak.ia@adjectus.com".equalsIgnoreCase(email)) {
      empOpt = internalAuditorRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com");
    }
    if (empOpt.isPresent()) {
      InternalAuditor emp = empOpt.get();
      return ResponseEntity.ok(
          new AuthResponse(
              null,
              emp.getId(),
              emp.getName(),
              emp.getEmail(),
              emp.getRole() != null && !emp.getRole().isBlank() ? emp.getRole() : "ROLE_AUDITOR",
              null,
              "EMPLOYEE",
              null,
              null,
              emp.getPhoneNum()));
    }

    var varOpt = variableRepository.findByEmailIgnoreCase(email);
    if (varOpt.isPresent()) {
      Variable variable = varOpt.get();
      Long vendorId = variable.getVendor() != null ? variable.getVendor().getId() : null;
      String vendorName = variable.getVendor() != null ? variable.getVendor().getName() : null;
      return ResponseEntity.ok(
          new AuthResponse(
              null,
              variable.getId(),
              variable.getName(),
              variable.getEmail(),
              variable.getRole() != null && !variable.getRole().isBlank()
                  ? variable.getRole()
                  : "ROLE_AUDITOR",
              variable.getAvatar(),
              "VARIABLE",
              vendorId,
              vendorName,
              variable.getPhoneNum()));
    }

    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
  }

  @PostMapping("/invite")
  public ResponseEntity<?> inviteUser(@Valid @RequestBody InviteRequest req) {
    String cleanEmail = req.email().toLowerCase().trim();
    var token = invitationService.createInvitation(cleanEmail, "SETUP");
    log.info("Invitation created and sent to '{}'", cleanEmail);
    return ResponseEntity.ok(
        Map.of(
            "message", "Password setup link sent successfully to " + cleanEmail,
            "email", cleanEmail));
  }

  @PostMapping("/forgot-password")
  public ResponseEntity<?> forgotPassword(@Valid @RequestBody InviteRequest req) {
    String cleanEmail = req.email().toLowerCase().trim();
    var token = invitationService.createInvitation(cleanEmail, "RESET");
    log.info("Password reset link created and sent to '{}'", cleanEmail);
    return ResponseEntity.ok(
        Map.of(
            "message", "Password reset link sent successfully to " + cleanEmail,
            "email", cleanEmail));
  }

  @GetMapping("/verify-invitation")
  public ResponseEntity<InvitationVerifyResponse> verifyInvitation(@RequestParam String token) {
    InvitationVerifyResponse response = invitationService.verifyToken(token);
    if (!response.valid()) {
      return ResponseEntity.badRequest().body(response);
    }
    return ResponseEntity.ok(response);
  }

  @PostMapping("/setup-password")
  public ResponseEntity<?> setupPassword(@Valid @RequestBody SetupPasswordRequest req) {
    invitationService.setupPassword(req.token(), req.password());
    return ResponseEntity.ok(
        Map.of("message", "Password set successfully. You can now sign in."));
  }
}
