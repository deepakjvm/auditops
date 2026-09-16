package com.adjectus.silver.controller;

import com.adjectus.silver.dto.auth.AuthResponse;
import com.adjectus.silver.dto.auth.LoginRequest;
import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.repository.ProjectMgrRepository;
import com.adjectus.silver.security.JwtService;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final JwtService jwtService;
  private final ProjectMgrRepository projectMgrRepository;
  private final UserDetailsService userDetailsService;

  @PostMapping("/login")
  public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
    String cleanEmail = request.email().toLowerCase().trim();
    try {
      authenticationManager.authenticate(
          new UsernamePasswordAuthenticationToken(cleanEmail, request.password()));
    } catch (Exception e) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", "Invalid email or password"));
    }

    ProjectManager pm =
        projectMgrRepository
            .findByEmail(cleanEmail)
            .orElseThrow(
                () ->
                    new BadCredentialsException("User not found with email: " + cleanEmail));

    UserDetails userDetails = userDetailsService.loadUserByUsername(cleanEmail);
    String token =
        jwtService.generateToken(
            userDetails,
            Map.of(
                "id", pm.getId(),
                "name", pm.getName() != null ? pm.getName() : "",
                "role", pm.getRole() != null ? pm.getRole() : "ROLE_PROJECT_MANAGER"));

    return ResponseEntity.ok(
        new AuthResponse(
            token,
            pm.getId(),
            pm.getName(),
            pm.getEmail(),
            pm.getRole() != null ? pm.getRole() : "ROLE_PROJECT_MANAGER",
            pm.getAvatar()));
  }

  @GetMapping("/me")
  public ResponseEntity<?> getCurrentUser(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String email = authentication.getName();
    ProjectManager pm =
        projectMgrRepository
            .findByEmail(email)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

    return ResponseEntity.ok(
        new AuthResponse(
            null,
            pm.getId(),
            pm.getName(),
            pm.getEmail(),
            pm.getRole() != null ? pm.getRole() : "ROLE_PROJECT_MANAGER",
            pm.getAvatar()));
  }
}
