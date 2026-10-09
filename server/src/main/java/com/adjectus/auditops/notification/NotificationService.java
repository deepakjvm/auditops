package com.adjectus.auditops.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedVarRepository;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.notification.dto.NotificationDto;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
  private final NotificationRepository repo;
  private final AuditRepository auditRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;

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

  @Scheduled(cron = "0 0 9 * * *")
  @Transactional
  public int checkAndTriggerOverdueAuditAlerts() {
    LocalDate thresholdDate = LocalDate.now().minusDays(3);
    List<Audit> overdueAudits = auditRepo.findCriticalOverdueAssignedAudits(thresholdDate);
    if (overdueAudits == null || overdueAudits.isEmpty()) {
      return 0;
    }

    int notificationsSent = 0;

    // 1. Alert for Project Managers (ROLE_PM)
    // Send at most one digest alert in a 23-hour window
    boolean pmAlertSent =
        repo.existsByRecipientRoleAndTypeAndCreatedAtAfter(
            "ROLE_PROJECT_MANAGER", "WARNING", LocalDateTime.now().minusHours(23))
        || repo.existsByRecipientRoleAndTypeAndCreatedAtAfter(
            "ROLE_PM", "WARNING", LocalDateTime.now().minusHours(23));
    if (!pmAlertSent) {
      int count = overdueAudits.size();
      String title = "Critical Overdue Audits Alert";
      String message =
          count == 1
              ? "1 assigned audit is 3+ days overdue and requires immediate follow-up."
              : count + " assigned audits are 3+ days overdue and require immediate follow-up.";
      String link = "/audits/assigned?filter=%7B%22status%22%3A%22due%22%7D";
      createNotification(null, "ROLE_PROJECT_MANAGER", title, message, "WARNING", link);
      notificationsSent++;
      log.info("Sent critical overdue alert to ROLE_PROJECT_MANAGER for {} audits", count);
    }

    // 2. Alert for Assigned Auditors
    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(overdueAudits);
    List<AssignedVariable> vars = assignedVarRepo.findByAuditIn(overdueAudits);

    Map<String, List<Audit>> auditsByAuditorEmail = new HashMap<>();
    for (AssignedEmployee ae : emps) {
      if (ae.getEmployee() != null
          && ae.getEmployee().getEmail() != null
          && !ae.getEmployee().getEmail().isBlank()) {
        auditsByAuditorEmail
            .computeIfAbsent(ae.getEmployee().getEmail().toLowerCase().trim(), k -> new ArrayList<>())
            .add(ae.getAudit());
      }
    }
    for (AssignedVariable av : vars) {
      if (av.getVariable() != null
          && av.getVariable().getEmail() != null
          && !av.getVariable().getEmail().isBlank()) {
        auditsByAuditorEmail
            .computeIfAbsent(av.getVariable().getEmail().toLowerCase().trim(), k -> new ArrayList<>())
            .add(av.getAudit());
      }
    }

    for (Map.Entry<String, List<Audit>> entry : auditsByAuditorEmail.entrySet()) {
      String auditorEmail = entry.getKey();
      List<Audit> userAudits = entry.getValue().stream().distinct().toList();
      // Send at most one overdue alert to this auditor in a 48-hour window
      boolean auditorAlertSent =
          repo.existsByRecipientEmailAndTypeAndCreatedAtAfter(
              auditorEmail, "WARNING", LocalDateTime.now().minusHours(48));
      if (!auditorAlertSent) {
        int count = userAudits.size();
        String title = "Overdue Audits Reminder";
        String message =
            count == 1
                ? "Audit #" + userAudits.get(0).getId() + " is 3+ days overdue. Please complete the audit or submit updates."
                : count + " of your assigned audits are 3+ days overdue. Please complete or submit updates.";
        createNotification(auditorEmail, "ROLE_AUDITOR", title, message, "WARNING", "/auditor/due");
        notificationsSent++;
        log.info("Sent critical overdue alert to auditor '{}' for {} audits", auditorEmail, count);
      }
    }

    return notificationsSent;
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
