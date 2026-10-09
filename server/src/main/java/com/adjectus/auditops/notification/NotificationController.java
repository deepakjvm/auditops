package com.adjectus.auditops.notification;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.adjectus.auditops.notification.dto.NotificationDto;

@Slf4j
@RestController
@RequiredArgsConstructor
public class NotificationController {
  private final NotificationService notificationService;

  private String extractEmail(Authentication auth) {
    return auth != null && auth.getName() != null ? auth.getName().toLowerCase().trim() : "";
  }

  private String extractRole(Authentication auth) {
    if (auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()) {
      return auth.getAuthorities().iterator().next().getAuthority();
    }
    return null;
  }

  @GetMapping("/api/notifications")
  public ResponseEntity<List<NotificationDto>> getNotifications(
      Authentication authentication,
      @RequestParam(defaultValue = "false") boolean unreadOnly,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    String email = extractEmail(authentication);
    String role = extractRole(authentication);
    List<NotificationDto> notifications =
        notificationService.getNotifications(email, role, unreadOnly, page, size);
    long unreadCount = notificationService.getUnreadCount(email, role);
    return ResponseEntity.ok()
        .header("X-Unread-Count", String.valueOf(unreadCount))
        .body(notifications);
  }

  @GetMapping("/api/notifications/unread-count")
  public ResponseEntity<Map<String, Object>> getUnreadCount(Authentication authentication) {
    String email = extractEmail(authentication);
    String role = extractRole(authentication);
    long count = notificationService.getUnreadCount(email, role);
    return ResponseEntity.ok(Map.of("unreadCount", count));
  }

  @PatchMapping("/api/notifications/{id}/read")
  public ResponseEntity<NotificationDto> markAsRead(
      Authentication authentication, @PathVariable Long id) {
    String email = extractEmail(authentication);
    String role = extractRole(authentication);
    return notificationService
        .markAsRead(id, email, role)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PatchMapping("/api/notifications/read-all")
  public ResponseEntity<Map<String, Object>> markAllAsRead(Authentication authentication) {
    String email = extractEmail(authentication);
    String role = extractRole(authentication);
    int updated = notificationService.markAllAsRead(email, role);
    return ResponseEntity.ok(Map.of("updated", updated));
  }

  @DeleteMapping("/api/notifications/{id}")
  public ResponseEntity<Void> deleteNotification(@PathVariable Long id) {
    boolean deleted = notificationService.deleteNotification(id);
    if (deleted) {
      return ResponseEntity.noContent().build();
    }
    return ResponseEntity.notFound().build();
  }

  @PostMapping("/api/notifications/check-overdue")
  public ResponseEntity<Map<String, Object>> checkOverdueAudits() {
    int count = notificationService.checkAndTriggerOverdueAuditAlerts();
    return ResponseEntity.ok(Map.of("notificationsSent", count));
  }
}
