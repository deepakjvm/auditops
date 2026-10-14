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
  void testUnauthenticatedAccessToProtectedEndpointReturns401() throws Exception {
    mockMvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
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
  void testBusinessHeadLoginAndAccessRules() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.chauhan@adjectus.com", "password", "password");

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.role").value("ROLE_BUSINESS_HEAD"))
            .andReturn();

    String token =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

    // Business Head CAN access internal auditors
    mockMvc
        .perform(
            get("/api/internal-auditors")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Business Head CAN access vendors
    mockMvc
        .perform(
            get("/api/vendors")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Business Head CAN access audits
    mockMvc
        .perform(get("/api/audits/pending/count").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testProjectManagerCannotAccessEmployees() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.pm@adjectus.com", "password", "password");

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

    // PM CAN read internal auditors (needed for audit filters)
    mockMvc
        .perform(
            get("/api/internal-auditors")
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // PM CANNOT modify/create internal auditors
    mockMvc
        .perform(
            post("/api/internal-auditors")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test\",\"phoneNum\":\"1234567890\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());

    // PM CAN access audits
    mockMvc
        .perform(get("/api/audits/pending/count").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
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

  @Test
  void testAuditorVariableLoginAndAccessRules() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.var@adjectus.com", "password", "password");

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
            .andExpect(jsonPath("$.email").value("deepak.var@adjectus.com"))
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
  void testBusinessHeadCreateAndUpdateEmployeeWithCodeAndLocation() throws Exception {
    Map<String, String> loginRequest =
        Map.of("email", "deepak.chauhan@adjectus.com", "password", "password");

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

    // Create employee with name, employeeCode, phoneNum, email, location, vehicle
    String createJson =
        """
        {
          "name": "Arun Verma",
          "employeeCode": "ADJ9991",
          "phoneNum": "9876543210",
          "email": "%s",
          "location": "Delhi NCR",
          "vehicle": "Car"
        }
        """
            .formatted(email);

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/internal-auditors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createJson)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Arun Verma"))
            .andExpect(jsonPath("$.employeeCode").value("ADJ9991"))
            .andExpect(jsonPath("$.phoneNum").value("9876543210"))
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.location").value("Delhi NCR"))
            .andExpect(jsonPath("$.vehicle").value("Car"))
            .andReturn();

    long employeeId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Update employee
    String updateJson =
        """
        {
          "name": "Arun Kumar Verma",
          "employeeCode": "ADJ9992",
          "phoneNum": "9876543210",
          "email": "%s",
          "location": "Mumbai",
          "vehicle": "Bike"
        }
        """
            .formatted(email);

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/internal-auditors/" + employeeId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Arun Kumar Verma"))
        .andExpect(jsonPath("$.employeeCode").value("ADJ9992"))
        .andExpect(jsonPath("$.location").value("Mumbai"))
        .andExpect(jsonPath("$.vehicle").value("Bike"));
  }
}
