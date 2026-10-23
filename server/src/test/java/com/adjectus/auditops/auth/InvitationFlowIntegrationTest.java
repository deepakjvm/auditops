package com.adjectus.auditops.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.mail.EmailService;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class InvitationFlowIntegrationTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private InternalAuditorRepository internalAuditorRepo;
  @Autowired private InvitationTokenRepository invitationTokenRepo;
  @Autowired private ProjectMgrRepository projectMgrRepo;
  @Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

  // Mock EmailService to avoid attempting network SMTP in tests
  @MockitoBean private EmailService emailService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final String TEST_EMAIL = "invitation.flow.auditor@adjectus.com";

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    cleanUp();
  }

  @AfterEach
  void tearDown() {
    cleanUp();
  }

  private void cleanUp() {
    java.util.List<String> emails =
        java.util.List.of(
            TEST_EMAIL,
            "nopw.auditor@adjectus.com",
            "haspw.auditor@adjectus.com",
            "inactive.auditor@adjectus.com",
            "inactive.pm@adjectus.com");
    for (String email : emails) {
      var tokens = invitationTokenRepo.findByEmailIgnoreCase(email);
      if (!tokens.isEmpty()) {
        invitationTokenRepo.deleteAll(tokens);
      }
      internalAuditorRepo.findByEmailIgnoreCase(email).ifPresent(internalAuditorRepo::delete);
      projectMgrRepo.findByEmailIgnoreCase(email).ifPresent(projectMgrRepo::delete);
    }
  }

  @Test
  void testCompleteInvitationAndPasswordSetupFlow() throws Exception {
    // 1. Create a user without a password (simulating seeded user or newly invited user)
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName("Flow Auditor");
    auditor.setEmail(TEST_EMAIL);
    auditor.setEmployeeCode("FLOW001");
    auditor.setPhoneNum("9876543210");
    auditor.setLocation("Delhi NCR");
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword(null);
    internalAuditorRepo.save(auditor);

    // 2. Attempt login before setting password -> expect 401 with passwordNotSet: true
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", TEST_EMAIL, "password", "randomAttempt"))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.passwordNotSet").value(true));

    // 3. Request invitation / setup link
    mockMvc
        .perform(
            post("/api/auth/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", TEST_EMAIL))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(TEST_EMAIL));

    // 4. Verify token exists in database
    var tokenOpt =
        invitationTokenRepo.findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(TEST_EMAIL);
    assertTrue(tokenOpt.isPresent(), "Invitation token must exist in database");
    InvitationToken token = tokenOpt.get();
    assertNotNull(token.getToken());
    assertFalse(token.getUsed());

    // 5. Verify the token endpoint
    mockMvc
        .perform(get("/api/auth/verify-invitation").param("token", token.getToken()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.email").value(TEST_EMAIL))
        .andExpect(jsonPath("$.name").value("Flow Auditor"));

    // 6. Setup new password
    String newPassword = "MySecurePassword2026!";
    mockMvc
        .perform(
            post("/api/auth/setup-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("token", token.getToken(), "password", newPassword))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").isNotEmpty());

    // 7. Verify token is now marked used
    var updatedToken = invitationTokenRepo.findByToken(token.getToken()).orElseThrow();
    assertTrue(updatedToken.getUsed(), "Token must be marked as used");
    assertNotNull(updatedToken.getUsedAt());

    // 8. Re-verifying used token fails
    mockMvc
        .perform(get("/api/auth/verify-invitation").param("token", token.getToken()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.valid").value(false));

    // 9. Login with new password succeeds!
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", TEST_EMAIL, "password", newPassword))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.email").value(TEST_EMAIL))
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"));

    // 10. Login with wrong password now fails with standard 401 without passwordNotSet
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", TEST_EMAIL, "password", "wrongSecret"))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.passwordNotSet").doesNotExist());
  }

  @Test
  void testInviteNonExistentUserReturns404() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "nonexistent@unknown.com"))))
        .andExpect(status().isNotFound());
  }

  @Test
  void testVerifyExpiredTokenFails() throws Exception {
    InvitationToken expiredToken =
        new InvitationToken(
            "expired-test-token-12345",
            TEST_EMAIL,
            "ROLE_AUDITOR",
            LocalDateTime.now().minusHours(1));
    invitationTokenRepo.save(expiredToken);

    mockMvc
        .perform(get("/api/auth/verify-invitation").param("token", "expired-test-token-12345"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.valid").value(false));
  }

  @Test
  void testSetupPasswordTooShortReturns400() throws Exception {
    InvitationToken token =
        new InvitationToken(
            "short-pw-token-12345",
            TEST_EMAIL,
            "ROLE_AUDITOR",
            LocalDateTime.now().plusHours(24));
    invitationTokenRepo.save(token);

    mockMvc
        .perform(
            post("/api/auth/setup-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("token", "short-pw-token-12345", "password", "123"))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testForgotPasswordFlow() throws Exception {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName("Reset Auditor");
    auditor.setEmail(TEST_EMAIL);
    auditor.setEmployeeCode("RESET001");
    auditor.setPhoneNum("9876543210");
    auditor.setLocation("Delhi NCR");
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword("InitialPassword123");
    internalAuditorRepo.save(auditor);

    // Call forgot-password
    mockMvc
        .perform(
            post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", TEST_EMAIL))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(TEST_EMAIL));

    // Verify token exists and has type "RESET"
    var tokenOpt =
        invitationTokenRepo.findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(TEST_EMAIL);
    assertTrue(tokenOpt.isPresent());
    InvitationToken token = tokenOpt.get();
    org.junit.jupiter.api.Assertions.assertEquals("RESET", token.getType());

    // Verify invitation endpoint returns type RESET
    mockMvc
        .perform(get("/api/auth/verify-invitation").param("token", token.getToken()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.type").value("RESET"));

    // Reset password
    String brandNewPassword = "BrandNewSecretPassword999!";
    mockMvc
        .perform(
            post("/api/auth/setup-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("token", token.getToken(), "password", brandNewPassword))))
        .andExpect(status().isOk());

    // Sign in with new password succeeds
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", TEST_EMAIL, "password", brandNewPassword))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty());
  }

  @Test
  void testForgotPasswordWhenPasswordNotSetFailsWith400() throws Exception {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName("NoPw Auditor");
    auditor.setEmail("nopw.auditor@adjectus.com");
    auditor.setEmployeeCode("NOPW001");
    auditor.setPhoneNum("9876543211");
    auditor.setLocation("Delhi NCR");
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword(null);
    internalAuditorRepo.save(auditor);

    mockMvc
        .perform(
            post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "nopw.auditor@adjectus.com"))))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.message")
                .value(
                    "You have not set up a password yet. Please use the Set Password page to create your initial password."));
  }

  @Test
  void testSetPasswordWhenPasswordAlreadySetFailsWith400() throws Exception {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName("HasPw Auditor");
    auditor.setEmail("haspw.auditor@adjectus.com");
    auditor.setEmployeeCode("HASPW001");
    auditor.setPhoneNum("9876543212");
    auditor.setLocation("Delhi NCR");
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword("ExistingPassword123!");
    internalAuditorRepo.save(auditor);

    mockMvc
        .perform(
            post("/api/auth/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "haspw.auditor@adjectus.com"))))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.message")
                .value(
                    "A password has already been set for this account. If you forgot your password, please use the Forgot Password page to reset it."));
  }

  @Test
  void testInactiveInternalAuditorCannotRequestInvitationOrLogin() throws Exception {
    String email = "inactive.auditor@adjectus.com";
    String password = "AuditorPassword123!";

    InternalAuditor auditor = new InternalAuditor();
    auditor.setName("Inactive Auditor");
    auditor.setEmail(email);
    auditor.setEmployeeCode("INACT001");
    auditor.setPhoneNum("9876543299");
    auditor.setLocation("Delhi NCR");
    auditor.setRole("ROLE_AUDITOR");
    auditor.setPassword(passwordEncoder.encode(password));
    auditor.setActive(false);
    internalAuditorRepo.save(auditor);

    // 1. Attempt login when inactive -> expect 401 with inactive message
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("Your account is inactive. Please contact the Business Head."));

    // 2. Attempt requesting invite/setup token when inactive -> expect 403 Forbidden
    mockMvc
        .perform(
            post("/api/auth/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email))))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("This account is inactive. Please contact the Business Head."));

    // 3. Mark active back
    auditor.setActive(true);
    internalAuditorRepo.save(auditor);

    // 4. Login now succeeds!
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"));
  }

  @Test
  void testInactiveProjectManagerCannotRequestInvitationOrLogin() throws Exception {
    String email = "inactive.pm@adjectus.com";
    String password = "PmPassword123!";

    ProjectManager pm = new ProjectManager();
    pm.setName("Inactive PM");
    pm.setEmail(email);
    pm.setEmployeeCode("PMINACT01");
    pm.setPhoneNum("9876543288");
    pm.setRole("ROLE_PROJECT_MANAGER");
    pm.setPassword(passwordEncoder.encode(password));
    pm.setActive(false);
    projectMgrRepo.save(pm);

    // 1. Attempt login when inactive -> expect 401 with inactive message
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("Your account is inactive. Please contact the Business Head."));

    // 2. Mark active back
    pm.setActive(true);
    projectMgrRepo.save(pm);

    // 3. Login now succeeds!
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.role").value("ROLE_PROJECT_MANAGER"));
  }
}
