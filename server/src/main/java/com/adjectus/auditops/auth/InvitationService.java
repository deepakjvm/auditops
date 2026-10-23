package com.adjectus.auditops.auth;

import jakarta.mail.MessagingException;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.auth.dto.InvitationVerifyResponse;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.mail.EmailService;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvitationService {

  private final InvitationTokenRepository invitationTokenRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VariableRepository variableRepo;
  private final PasswordEncoder passwordEncoder;
  private final EmailService emailService;

  @Value("${app.frontend.url:${APP_FRONTEND_URL:${app.cors.allowed-origin:http://localhost:5173}}}")
  private String frontendUrl;

  private record UserInfo(
      String email, String name, String role, boolean hasPassword, boolean active) {}

  private Optional<UserInfo> findUserInfo(String email) {
    String clean = email.toLowerCase().trim();

    var bh = businessHeadRepo.findByEmailIgnoreCase(clean);
    if (bh.isPresent()) {
      BusinessHead b = bh.get();
      return Optional.of(
          new UserInfo(
              b.getEmail(),
              b.getName(),
              b.getRole() != null ? b.getRole() : "ROLE_BUSINESS_HEAD",
              b.getPassword() != null && !b.getPassword().isBlank(),
              true));
    }

    var pm = projectMgrRepo.findByEmailIgnoreCase(clean);
    if (pm.isPresent()) {
      ProjectManager p = pm.get();
      return Optional.of(
          new UserInfo(
              p.getEmail(),
              p.getName(),
              p.getRole() != null ? p.getRole() : "ROLE_PROJECT_MANAGER",
              p.getPassword() != null && !p.getPassword().isBlank(),
              p.getActive() == null || p.getActive()));
    }

    var emp = internalAuditorRepo.findByEmailIgnoreCase(clean);
    if (emp.isPresent()) {
      InternalAuditor a = emp.get();
      return Optional.of(
          new UserInfo(
              a.getEmail(),
              a.getName(),
              a.getRole() != null ? a.getRole() : "ROLE_AUDITOR",
              a.getPassword() != null && !a.getPassword().isBlank(),
              a.getActive() == null || a.getActive()));
    }

    var varOpt = variableRepo.findByEmailIgnoreCase(clean);
    if (varOpt.isPresent()) {
      Variable v = varOpt.get();
      boolean active =
          v.getVendor() == null
              || v.getVendor().getActive() == null
              || v.getVendor().getActive();
      return Optional.of(
          new UserInfo(
              v.getEmail(),
              v.getName(),
              v.getRole() != null ? v.getRole() : "ROLE_AUDITOR",
              v.getPassword() != null && !v.getPassword().isBlank(),
              active));
    }

    return Optional.empty();
  }

  public boolean userExists(String email) {
    return findUserInfo(email).isPresent();
  }

  public boolean isPasswordSet(String email) {
    return findUserInfo(email).map(UserInfo::hasPassword).orElse(false);
  }

  private String getBaseFrontendUrl() {
    if (frontendUrl == null || frontendUrl.isBlank() || frontendUrl.equals("*")) {
      return "http://localhost:5173";
    }
    String first = frontendUrl.split(",")[0].trim();
    if (first.endsWith("/")) {
      return first.substring(0, first.length() - 1);
    }
    return first;
  }

  @Transactional
  public InvitationToken createInvitation(String email, String tokenType) {
    String cleanEmail = email.toLowerCase().trim();
    UserInfo userInfo =
        findUserInfo(cleanEmail)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No registered account found with email: "
                            + cleanEmail
                            + ". Please contact the Business Head at bh1@example.com."));

    String effectiveType =
        tokenType != null && tokenType.equalsIgnoreCase("RESET") ? "RESET" : "SETUP";

    if (!userInfo.active()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN,
          "This account is inactive. Please contact the Business Head.");
    }

    if ("RESET".equalsIgnoreCase(effectiveType) && !userInfo.hasPassword()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "You have not set up a password yet. Please use the Set Password page to create your initial password.");
    }

    if ("SETUP".equalsIgnoreCase(effectiveType) && userInfo.hasPassword()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "A password has already been set for this account. If you forgot your password, please use the Forgot Password page to reset it.");
    }

    // Invalidate existing unused tokens for this email
    var existingTokens = invitationTokenRepo.findByEmailIgnoreCase(cleanEmail);
    for (var t : existingTokens) {
      if (!Boolean.TRUE.equals(t.getUsed())) {
        t.setUsed(true);
        t.setUsedAt(LocalDateTime.now());
      }
    }
    if (!existingTokens.isEmpty()) {
      invitationTokenRepo.saveAll(existingTokens);
    }

    String tokenStr =
        UUID.randomUUID().toString().replace("-", "")
            + UUID.randomUUID().toString().replace("-", "");
    LocalDateTime expiry = LocalDateTime.now().plusHours(48);

    InvitationToken token =
        new InvitationToken(tokenStr, cleanEmail, userInfo.role(), effectiveType, expiry);
    token = invitationTokenRepo.save(token);

    sendPasswordEmail(cleanEmail, userInfo.name(), tokenStr, effectiveType);

    return token;
  }

  @Transactional
  public InvitationToken createInvitation(String email) {
    return createInvitation(email, "SETUP");
  }

  public InvitationVerifyResponse verifyToken(String tokenStr) {
    if (tokenStr == null || tokenStr.isBlank()) {
      return InvitationVerifyResponse.invalid("Token is required.");
    }

    Optional<InvitationToken> tokenOpt = invitationTokenRepo.findByToken(tokenStr.trim());
    if (tokenOpt.isEmpty()) {
      return InvitationVerifyResponse.invalid("Invalid or non-existent link.");
    }

    InvitationToken token = tokenOpt.get();
    if (Boolean.TRUE.equals(token.getUsed())) {
      return InvitationVerifyResponse.invalid(
          "This link has already been used. Please request a new link.");
    }

    if (token.getExpiryDate().isBefore(LocalDateTime.now())) {
      return InvitationVerifyResponse.invalid(
          "This link has expired. Please request a new link.");
    }

    UserInfo info =
        findUserInfo(token.getEmail())
            .orElse(new UserInfo(token.getEmail(), "User", token.getRole(), false, true));

    if (!info.active()) {
      return InvitationVerifyResponse.invalid(
          "This account is inactive. Please contact the Business Head.");
    }

    return InvitationVerifyResponse.valid(
        token.getEmail(), info.name(), info.role(), token.getType());
  }

  @Transactional
  public void setupPassword(String tokenStr, String newPassword) {
    if (tokenStr == null || tokenStr.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token is required");
    }
    if (newPassword == null || newPassword.trim().length() < 6) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Password must be at least 6 characters long");
    }

    InvitationVerifyResponse verifyResponse = verifyToken(tokenStr);
    if (!verifyResponse.valid()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, verifyResponse.message());
    }

    InvitationToken token =
        invitationTokenRepo
            .findByToken(tokenStr.trim())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Token not found"));

    String cleanEmail = token.getEmail().toLowerCase().trim();
    String encodedPassword = passwordEncoder.encode(newPassword);

    boolean updated = false;

    var bhOpt = businessHeadRepo.findByEmailIgnoreCase(cleanEmail);
    if (bhOpt.isPresent()) {
      BusinessHead bh = bhOpt.get();
      bh.setPassword(encodedPassword);
      businessHeadRepo.save(bh);
      updated = true;
    }

    if (!updated) {
      var pmOpt = projectMgrRepo.findByEmailIgnoreCase(cleanEmail);
      if (pmOpt.isPresent()) {
        ProjectManager pm = pmOpt.get();
        pm.setPassword(encodedPassword);
        projectMgrRepo.save(pm);
        updated = true;
      }
    }

    if (!updated) {
      var empOpt = internalAuditorRepo.findByEmailIgnoreCase(cleanEmail);
      if (empOpt.isPresent()) {
        InternalAuditor emp = empOpt.get();
        emp.setPassword(encodedPassword);
        internalAuditorRepo.save(emp);
        updated = true;
      }
    }

    if (!updated) {
      var varOpt = variableRepo.findByEmailIgnoreCase(cleanEmail);
      if (varOpt.isPresent()) {
        Variable v = varOpt.get();
        v.setPassword(encodedPassword);
        variableRepo.save(v);
        updated = true;
      }
    }

    if (!updated) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "User profile not found for email: " + cleanEmail);
    }

    token.setUsed(true);
    token.setUsedAt(LocalDateTime.now());
    invitationTokenRepo.save(token);

    log.info("Successfully updated password for user '{}'", cleanEmail);
  }

  private void sendPasswordEmail(String toEmail, String name, String tokenStr, String type) {
    boolean isReset = "RESET".equalsIgnoreCase(type);
    String targetPath = isReset ? "/#/reset-password?token=" : "/#/set-password?token=";
    String setupUrl = getBaseFrontendUrl() + targetPath + tokenStr;
    String displayName = name != null && !name.isBlank() ? name : "Team Member";
    String subject = isReset ? "AuditOps - Reset your password" : "AuditOps - Set up your password";
    String actionHeading = isReset ? "Reset Your Password" : "Set Up Your Password";
    String buttonText = isReset ? "Reset Password" : "Set Up Password";
    String bodyIntro =
        isReset
            ? "We received a request to reset your password for the AuditOps operations platform. Please click the button below to choose a new password."
            : "You requested a link to set up your password for the AuditOps operations platform. Please click the button below to set up your password and activate your account.";

    String html =
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; background-color: #f8fafc; margin: 0; padding: 24px; color: #1e293b; }
            .container { max-width: 560px; margin: 0 auto; background: #ffffff; border-radius: 8px; border: 1px solid #e2e8f0; padding: 36px 32px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05); }
            .header { text-align: center; margin-bottom: 28px; }
            .title { font-size: 22px; font-weight: 700; color: #0f172a; margin: 0; }
            .subtitle { font-size: 13px; color: #64748b; margin-top: 4px; }
            .content { font-size: 15px; line-height: 1.6; color: #334155; }
            .button-wrapper { text-align: center; margin: 32px 0; }
            .button { background-color: #0f172a; color: #ffffff !important; padding: 13px 28px; font-size: 15px; font-weight: 600; text-decoration: none; border-radius: 6px; display: inline-block; }
            .link-text { font-size: 13px; color: #64748b; word-break: break-all; margin-top: 20px; }
            .footer { font-size: 12px; color: #94a3b8; text-align: center; margin-top: 32px; border-top: 1px solid #f1f5f9; padding-top: 20px; }
          </style>
        </head>
        <body>
          <div class="container">
            <div class="header">
              <h1 class="title">AuditOps</h1>
              <div class="subtitle">Adjectus Operations Management</div>
            </div>
            <div class="content">
              <p>Hello <strong>%s</strong>,</p>
              <p>%s</p>
              <div class="button-wrapper">
                <a href="%s" class="button" target="_blank">%s</a>
              </div>
              <p style="font-size: 13px; color: #64748b;">This link is valid for <strong>48 hours</strong>.</p>
              <div class="link-text">
                If the button above does not work, copy and paste this link into your browser:<br/>
                <a href="%s" style="color: #0284c7;">%s</a>
              </div>
            </div>
            <div class="footer">
              Adjectus Services Pvt Ltd &bull; If you did not request this, you can safely ignore this email.
            </div>
          </div>
        </body>
        </html>
        """.formatted(displayName, bodyIntro, setupUrl, buttonText, setupUrl, setupUrl);

    try {
      emailService.sendHtmlMessage(toEmail, subject, html);
      log.info("{} email successfully sent to '{}'", actionHeading, toEmail);
    } catch (MessagingException e) {
      log.warn("Failed to send HTML email to '{}', falling back to plain text: {}", toEmail, e.getMessage());
      try {
        String plainText =
            "Hello "
                + displayName
                + ",\n\n"
                + bodyIntro
                + "\n\nPlease click the following link:\n\n"
                + setupUrl
                + "\n\n"
                + "This link will expire in 48 hours.\n\n"
                + "Adjectus Services Pvt Ltd";
        emailService.sendSimpleMessage(toEmail, subject, plainText);
      } catch (Exception ex) {
        log.error("Failed to send plain text email to '{}': {}", toEmail, ex.getMessage());
      }
    } catch (Exception e) {
      log.error("Error sending email to '{}': {}", toEmail, e.getMessage());
    }
  }
}
