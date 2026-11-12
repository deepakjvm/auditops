package com.adjectus.auditops.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class AuthControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  @Test
  void testLoginWithWrongPasswordReturns401() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.pm@adjectus.com", "password", "wrongpassword");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void testLoginSuccessAndAccessProtectedEndpoint() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.pm@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.email").value("deepak.pm@adjectus.com"))
            .andReturn();

    String responseBody = result.getResponse().getContentAsString();
    String token = objectMapper.readTree(responseBody).get("token").asText();

    // Access protected endpoint with Bearer token
    mockMvc
        .perform(
            get("/api/clients")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Access /api/auth/me
    mockMvc
        .perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("deepak.pm@adjectus.com"));
  }

  @Test
  void testAuditorEmployeeLoginAndAccessRules() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.emp@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
            .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
            .andExpect(jsonPath("$.email").value("deepak.emp@adjectus.com"))
            .andReturn();

    String token =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // Auditor CAN access /api/auth/me
    mockMvc
        .perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"));

    // Auditor CAN access auditor profile
    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.stats").exists());

    // Auditor CAN access their audits
    mockMvc
        .perform(get("/api/auditor/audits").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Auditor CANNOT access PM-only audit creation or PM endpoints
    mockMvc
        .perform(get("/api/audits/pending/count").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }
}
