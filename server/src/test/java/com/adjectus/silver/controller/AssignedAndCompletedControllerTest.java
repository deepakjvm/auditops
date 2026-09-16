package com.adjectus.silver.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

@SpringBootTest
@ActiveProfiles("dev")
public class AssignedAndCompletedControllerTest {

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

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void testGetAssignedAudits() throws Exception {
    String pmToken = getPmToken();

    // Anonymous should be unauthorized
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isUnauthorized());

    // PM should be authorized and get Content-Range header
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testGetCompletedAudits() throws Exception {
    String pmToken = getPmToken();

    // Anonymous should be unauthorized
    mockMvc
        .perform(
            get("/api/audits/completed")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isUnauthorized());

    // PM should be authorized and get Content-Range header
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testPmCanGetEmployees() throws Exception {
    String pmToken = getPmToken();

    mockMvc
        .perform(
            get("/api/employees")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testAssignedAuditsFilters() throws Exception {
    String pmToken = getPmToken();

    // Test filter by vendorId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"vendorId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by employeeId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"employeeId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by variableId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"variableId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by brandId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test aggregates with filters
    mockMvc
        .perform(
            get("/api/audits/assigned/aggregates")
                .header("Authorization", "Bearer " + pmToken)
                .param("filter", "{\"vendorId\":1,\"employeeId\":1,\"variableId\":1,\"brandId\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void testCompletedAuditsFiltersAndForClient() throws Exception {
    String pmToken = getPmToken();

    // Test filter by vendorId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"vendorId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by employeeId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"employeeId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by variableId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"variableId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by brandId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test getForClient endpoint
    mockMvc
        .perform(
            get("/api/audits/completed/forClient/1")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test completed aggregates with filters
    mockMvc
        .perform(
            get("/api/audits/completed/aggregates")
                .header("Authorization", "Bearer " + pmToken)
                .param("filter", "{\"vendorId\":1,\"employeeId\":1,\"variableId\":1,\"brandId\":1}"))
        .andExpect(status().isOk());
  }
}
