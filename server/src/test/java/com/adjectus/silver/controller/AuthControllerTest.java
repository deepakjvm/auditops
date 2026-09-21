package com.adjectus.silver.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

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

  @Test
  void testAuditorEmployeeLoginAndAccessRules() throws Exception {
    Map<String, String> request =
        Map.of("email", "auditor.emp@adjectus.com", "password", "password");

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
            .andExpect(jsonPath("$.email").value("auditor.emp@adjectus.com"))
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
        .perform(
            get("/api/audits/pending/count")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void testAuditorVariableLoginAndAccessRules() throws Exception {
    Map<String, String> request =
        Map.of("email", "auditor.var@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
            .andExpect(jsonPath("$.auditorType").value("VARIABLE"))
            .andExpect(jsonPath("$.email").value("auditor.var@adjectus.com"))
            .andReturn();

    String token =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // Variable Auditor CAN access auditor profile
    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditorType").value("VARIABLE"))
        .andExpect(jsonPath("$.stats").exists());

    // Variable Auditor CAN access their audits
    mockMvc
        .perform(get("/api/auditor/audits").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  @Transactional
  void testAdminCreateAndUpdateEmployeeWithDesignationAndVehicle() throws Exception {
    Map<String, String> loginRequest =
        Map.of("email", "admin@adjectus.com", "password", "password");

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(loginRequest)))
            .andExpect(status().isOk())
            .andReturn();

    String token =
        objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();

    String email = "arun." + System.currentTimeMillis() + "@adjectus.com";

    // Create employee with name, phoneNum, email, designation, vehicle
    String createJson =
        """
        {
          "name": "Arun Verma",
          "phoneNum": "9876543210",
          "email": "%s",
          "designation": "L2",
          "vehicle": "Car"
        }
        """.formatted(email);

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/employees")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createJson)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Arun Verma"))
            .andExpect(jsonPath("$.phoneNum").value("9876543210"))
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.designation").value("L2"))
            .andExpect(jsonPath("$.vehicle").value("Car"))
            .andReturn();

    long employeeId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Update employee
    String updateJson =
        """
        {
          "name": "Arun Kumar Verma",
          "phoneNum": "9876543210",
          "email": "%s",
          "designation": "L3",
          "vehicle": "Bike"
        }
        """.formatted(email);

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/employees/" + employeeId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Arun Kumar Verma"))
        .andExpect(jsonPath("$.designation").value("L3"))
        .andExpect(jsonPath("$.vehicle").value("Bike"));
  }
}
