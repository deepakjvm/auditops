package com.adjectus.auditops.admin;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class AdminDashboardTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String loginAndGetToken(String email, String password) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", password);
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();

    Map<?, ?> response = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
    return (String) response.get("token");
  }

  @Test
  void testUnauthorizedWhenNoToken() throws Exception {
    mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
  }

  @Test
  void testForbiddenWhenPmRoleAccessesAdminDashboard() throws Exception {
    String pmToken = loginAndGetToken("pm@adjectus.com", "password");
    mockMvc
        .perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void testAdminCanFetchDashboardSuccessfully() throws Exception {
    String adminToken = loginAndGetToken("admin@adjectus.com", "password");

    mockMvc
        .perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.audits").exists())
        .andExpect(jsonPath("$.audits.totalAudits").isNumber())
        .andExpect(jsonPath("$.audits.completedAudits").isNumber())
        .andExpect(jsonPath("$.audits.activeAudits").isNumber())
        .andExpect(jsonPath("$.audits.scheduledAudits").isNumber())
        .andExpect(jsonPath("$.audits.pendingAudits").isNumber())
        .andExpect(jsonPath("$.audits.completionRate").isNumber())
        .andExpect(jsonPath("$.financials").exists())
        .andExpect(jsonPath("$.financials.totalProformas").isNumber())
        .andExpect(jsonPath("$.financials.totalAmount").isNumber())
        .andExpect(jsonPath("$.financials.totalGrossAmount").isNumber())
        .andExpect(jsonPath("$.workforce").exists())
        .andExpect(jsonPath("$.workforce.totalProjectManagers").isNumber())
        .andExpect(jsonPath("$.workforce.totalFieldWorkforce").isNumber())
        .andExpect(jsonPath("$.ecosystem").exists())
        .andExpect(jsonPath("$.ecosystem.totalClients").isNumber())
        .andExpect(jsonPath("$.projectManagers").isArray())
        .andExpect(jsonPath("$.topClients").isArray())
        .andExpect(jsonPath("$.cityDistribution").isArray());
  }

  @Test
  void testAdminCanFetchProjectManagersList() throws Exception {
    String adminToken = loginAndGetToken("admin@adjectus.com", "password");

    mockMvc
        .perform(get("/api/admin/project-managers").header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());
  }

  @Test
  void testAdminCanFilterDashboardByDate() throws Exception {
    String adminToken = loginAndGetToken("admin@adjectus.com", "password");

    mockMvc
        .perform(
            get("/api/admin/dashboard")
                .param("from", "2026-01-01")
                .param("to", "2026-12-31")
                .header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.audits").exists())
        .andExpect(jsonPath("$.projectManagers").isArray());
  }
}
