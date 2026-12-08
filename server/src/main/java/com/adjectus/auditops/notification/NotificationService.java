package com.adjectus.auditops.notification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.notification.dto.NotificationDto;

@Service
@RequiredArgsConstructor
public class NotificationService {
  private final NotificationRepository repo;

  @Transactional(readOnly = true)
  public List<NotificationDto> getNotifications(
      String email, String role, boolean unreadOnly, int page, int size) {
    Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size));
    List<Notification> list =
        unreadOnly
            ? repo.findUserUnreadNotifications(email, role, pageable)
            : repo.findUserNotifications(email, role, pageable);
    return list.stream().map(this::toDto).toList();
  }

  @Transactional(readOnly = true)
  public long getUnreadCount(String email, String role) {
    return repo.countUnread(email, role);
  }

  @Transactional
  public Optional<NotificationDto> markAsRead(Long id, String email, String role) {
    Optional<Notification> opt = repo.findById(id);
    if (opt.isEmpty()) {
      return Optional.empty();
    }
    Notification n = opt.get();
    n.setIsRead(true);
    n.setReadAt(LocalDateTime.now());
    return Optional.of(toDto(repo.save(n)));
  }

  @Transactional
  public int markAllAsRead(String email, String role) {
    return repo.markAllAsRead(email, role);
  }

  @Transactional
  public Notification createNotification(
      String recipientEmail,
      String recipientRole,
      String title,
      String message,
      String type,
      String link) {
    Notification n = new Notification();
    n.setRecipientEmail(recipientEmail);
    n.setRecipientRole(recipientRole);
    n.setTitle(title);
    n.setMessage(message);
    n.setType(type != null ? type : "INFO");
    n.setLink(link);
    n.setIsRead(false);
    n.setCreatedAt(LocalDateTime.now());
    return repo.save(n);
  }

  @Transactional(readOnly = true)
  public boolean existsNotificationForRoleAndLink(String role, String type, String link) {
    return repo.existsByRecipientRoleAndTypeAndLink(role, type, link);
  }

  @Transactional
  public boolean deleteNotification(Long id) {
    if (repo.existsById(id)) {
      repo.deleteById(id);
      return true;
    }
    return false;
  }

  public NotificationDto toDto(Notification n) {
    return new NotificationDto(
        n.getId(),
        n.getRecipientEmail(),
        n.getRecipientRole(),
        n.getTitle(),
        n.getMessage(),
        n.getType(),
        n.getLink(),
        n.getIsRead(),
        n.getCreatedAt(),
        n.getReadAt());
  }
}
