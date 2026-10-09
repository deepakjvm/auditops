package com.adjectus.auditops.notification;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

  @Query(
      """
      SELECT n FROM Notification n
      WHERE (lower(n.recipientEmail) = lower(:email)
         OR (n.recipientEmail IS NULL AND (
             n.recipientRole IS NULL
             OR n.recipientRole = :role
             OR (:role = 'ROLE_PROJECT_MANAGER' AND n.recipientRole = 'ROLE_PM')
             OR (:role = 'ROLE_PM' AND n.recipientRole = 'ROLE_PROJECT_MANAGER')
         )))
      ORDER BY n.createdAt DESC
  """)
  List<Notification> findUserNotifications(
      @Param("email") String email, @Param("role") String role, Pageable pageable);

  @Query(
      """
      SELECT n FROM Notification n
      WHERE n.isRead = false
      AND (lower(n.recipientEmail) = lower(:email)
         OR (n.recipientEmail IS NULL AND (
             n.recipientRole IS NULL
             OR n.recipientRole = :role
             OR (:role = 'ROLE_PROJECT_MANAGER' AND n.recipientRole = 'ROLE_PM')
             OR (:role = 'ROLE_PM' AND n.recipientRole = 'ROLE_PROJECT_MANAGER')
         )))
      ORDER BY n.createdAt DESC
  """)
  List<Notification> findUserUnreadNotifications(
      @Param("email") String email, @Param("role") String role, Pageable pageable);

  @Query(
      """
      SELECT COUNT(n) FROM Notification n
      WHERE n.isRead = false
      AND (lower(n.recipientEmail) = lower(:email)
         OR (n.recipientEmail IS NULL AND (
             n.recipientRole IS NULL
             OR n.recipientRole = :role
             OR (:role = 'ROLE_PROJECT_MANAGER' AND n.recipientRole = 'ROLE_PM')
             OR (:role = 'ROLE_PM' AND n.recipientRole = 'ROLE_PROJECT_MANAGER')
         )))
  """)
  long countUnread(@Param("email") String email, @Param("role") String role);

  @Modifying
  @Query(
      """
      UPDATE Notification n
      SET n.isRead = true, n.readAt = CURRENT_TIMESTAMP
      WHERE n.isRead = false
      AND (lower(n.recipientEmail) = lower(:email)
         OR (n.recipientEmail IS NULL AND (
             n.recipientRole IS NULL
             OR n.recipientRole = :role
             OR (:role = 'ROLE_PROJECT_MANAGER' AND n.recipientRole = 'ROLE_PM')
             OR (:role = 'ROLE_PM' AND n.recipientRole = 'ROLE_PROJECT_MANAGER')
         )))
  """)
  int markAllAsRead(@Param("email") String email, @Param("role") String role);

  boolean existsByRecipientRoleAndTypeAndLink(
      String recipientRole, String type, String link);

  boolean existsByRecipientRoleAndTypeAndCreatedAtAfter(
      String recipientRole, String type, LocalDateTime after);

  boolean existsByRecipientEmailAndTypeAndCreatedAtAfter(
      String recipientEmail, String type, LocalDateTime after);
}
