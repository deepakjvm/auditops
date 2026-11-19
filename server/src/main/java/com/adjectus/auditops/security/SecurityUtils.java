package com.adjectus.auditops.security;

import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

  private SecurityUtils() {}

  public static Optional<Authentication> getAuthentication() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
      return Optional.of(auth);
    }
    return Optional.empty();
  }

  public static Optional<String> getCurrentUserEmail() {
    return getAuthentication().map(Authentication::getName);
  }

  public static boolean isCurrentUserPm() {
    return getAuthentication()
        .map(
            auth ->
                auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch("ROLE_PROJECT_MANAGER"::equalsIgnoreCase))
        .orElse(false);
  }

  public static boolean isCurrentUserBusinessHead() {
    return getAuthentication()
        .map(
            auth ->
                auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch("ROLE_BUSINESS_HEAD"::equalsIgnoreCase))
        .orElse(false);
  }

  public static boolean isCurrentUserAuditor() {
    return getAuthentication()
        .map(
            auth ->
                auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch("ROLE_AUDITOR"::equalsIgnoreCase))
        .orElse(false);
  }

  public static boolean isCurrentUserOyoPm() {
    return getAuthentication()
        .map(
            auth ->
                auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch(a -> "ROLE_OYO_PM".equalsIgnoreCase(a) || "OYO_PM".equalsIgnoreCase(a)))
        .orElse(false);
  }

  public static String getCurrentPmEmailOrNull() {
    return isCurrentUserPm() ? getCurrentUserEmail().orElse(null) : null;
  }

  public static String getCurrentOyoPmEmailOrNull() {
    return isCurrentUserOyoPm() ? getCurrentUserEmail().orElse(null) : null;
  }

  public static Boolean getOyoPmFilter() {
    if (isCurrentUserOyoPm()) {
      return Boolean.TRUE;
    }
    if (isCurrentUserPm()) {
      return Boolean.FALSE;
    }
    return null;
  }
}
