package com.adjectus.silver.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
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
public class VendorAndVariableControllerTest {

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

  private String getAdminToken() throws Exception {
    Map<String, String> request = Map.of("email", "admin@adjectus.com", "password", "password");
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
  void testAdminCanCreateVendorWithInitialVariablesAndManageThem() throws Exception {
    String token = getAdminToken();

    // Create vendor with 2 initial variable auditors
    Map<String, Object> vendorReq =
        Map.of(
            "name", "Apex Auditing Solutions",
            "phoneNum", "+91 9123456780",
            "variables",
            List.of(
                Map.of("name", "John Auditor", "phoneNum", "+91 9111111111"),
                Map.of("name", "Jane Auditor", "phoneNum", "+91 9222222222")));

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/vendors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(vendorReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Apex Auditing Solutions"))
            .andExpect(jsonPath("$.variables").isArray())
            .andReturn();

    long vendorId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Get vendor by ID
    mockMvc
        .perform(get("/api/vendors/" + vendorId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Apex Auditing Solutions"))
        .andExpect(jsonPath("$.variables").isArray());

    // List vendors with search query
    mockMvc
        .perform(
            get("/api/vendors")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{\"q\":\"Apex\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());

    // List variables filtered by vendorId
    mockMvc
        .perform(
            get("/api/variables")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"vendorId\":" + vendorId + "}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());

    // Add another variable directly via POST /api/variables
    Map<String, Object> newVarReq =
        Map.of("name", "Bob Auditor", "phoneNum", "+91 9333333333", "vendorId", vendorId);

    MvcResult varCreateResult =
        mockMvc
            .perform(
                post("/api/variables")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(newVarReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Bob Auditor"))
            .andExpect(jsonPath("$.vendorId").value(vendorId))
            .andReturn();

    long variableId =
        objectMapper
            .readTree(varCreateResult.getResponse().getContentAsString())
            .get("id")
            .asLong();

    // Update the variable
    Map<String, Object> updateVarReq =
        Map.of("name", "Bob Auditor Sr", "phoneNum", "+91 9444444444", "vendorId", vendorId);

    mockMvc
        .perform(
            put("/api/variables/" + variableId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateVarReq))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Bob Auditor Sr"));

    // Delete the variable
    mockMvc
        .perform(delete("/api/variables/" + variableId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Delete the vendor
    mockMvc
        .perform(delete("/api/vendors/" + vendorId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testProjectManagerCanReadVendorsAndVariablesButCannotCreate() throws Exception {
    String pmToken = getPmToken();

    // PM CAN read vendors
    mockMvc
        .perform(
            get("/api/vendors")
                .param("range", "[0,5]")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CAN read variables
    mockMvc
        .perform(
            get("/api/variables")
                .param("range", "[0,5]")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CANNOT create vendor
    Map<String, Object> createVendor =
        Map.of("name", "PmVendor", "phoneNum", "1234567890");

    mockMvc
        .perform(
            post("/api/vendors")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createVendor))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());

    // PM CANNOT create variable
    Map<String, Object> createVar =
        Map.of("name", "PmVar", "phoneNum", "123");

    mockMvc
        .perform(
            post("/api/variables")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createVar))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());
  }
}
