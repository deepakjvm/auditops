package com.adjectus.silver.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest
@ActiveProfiles("dev")
public class AuthControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .apply(springSecurity())
            .build();
  }

  @Test
  void testUnauthenticatedAccessToProtectedEndpointReturns401() throws Exception {
    mockMvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
  }

  @Test
  void testLoginWithWrongPasswordReturns401() throws Exception {
    Map<String, String> request =
        Map.of("email", "pm@adjectus.com", "password", "wrongpassword");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void testLoginSuccessAndAccessProtectedEndpoint() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.email").value("pm@adjectus.com"))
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
        .andExpect(jsonPath("$.email").value("pm@adjectus.com"));
  }

  @Test
  void testAdminLoginAndAccessRules() throws Exception {
    Map<String, String> request = Map.of("email", "admin@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.role").value("ROLE_ADMIN"))
            .andReturn();

    String token =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // Admin CAN access employees
    mockMvc
        .perform(
            get("/api/employees")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Admin CAN access vendors
    mockMvc
        .perform(
            get("/api/vendors")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Admin CANNOT access audits
    mockMvc
        .perform(
            get("/api/audits/pending/count")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void testProjectManagerCannotAccessEmployees() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();

    String token =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // PM CAN read employees (needed for audit filters)
    mockMvc
        .perform(
            get("/api/employees")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // PM CANNOT modify/create employees
    mockMvc
        .perform(
            post("/api/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test\",\"phoneNum\":\"1234567890\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());

    // PM CAN access audits
    mockMvc
        .perform(
            get("/api/audits/pending/count")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }
}
