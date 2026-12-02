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
  void testLoginAndAccessProtectedEndpoints() throws Exception {
    // 1. Wrong password returns 401
    Map<String, String> wrongRequest =
        Map.of("email", "deepak.pm@adjectus.com", "password", "wrongpassword");
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(wrongRequest)))
        .andExpect(status().isUnauthorized());

    // 2. Successful login returns token
    Map<String, String> validRequest =
        Map.of("email", "deepak.pm@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.email").value("deepak.pm@adjectus.com"))
            .andReturn();

    String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // Access protected endpoint and /api/auth/me
    mockMvc
        .perform(
            get("/api/clients")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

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

    // Auditor CAN access /api/auth/me, /api/auditor/profile, /api/auditor/audits
    mockMvc
        .perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"));

    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.stats").exists());

    mockMvc
        .perform(get("/api/auditor/audits").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Auditor CANNOT access PM-only audit creation or PM endpoints
    mockMvc
        .perform(get("/api/audits/unscheduled/count").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }
}
