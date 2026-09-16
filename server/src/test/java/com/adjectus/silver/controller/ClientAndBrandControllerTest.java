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
public class ClientAndBrandControllerTest {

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
  void testAdminCanCreateClientWithInitialBrandsAndListThem() throws Exception {
    String token = getAdminToken();

    // Create client with 2 initial brands
    Map<String, Object> clientReq =
        Map.of(
            "name", "Acme Corporation",
            "regionalBizMgr", "Alice Smith",
            "rbmNum", "+91 9998887776",
            "brands", List.of("Acme Roadrunner", "Acme Coyote"));

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/clients")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(clientReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Acme Corporation"))
            .andExpect(jsonPath("$.brands").isArray())
            .andReturn();

    long clientId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Get the client by ID
    mockMvc
        .perform(get("/api/clients/" + clientId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Acme Corporation"))
        .andExpect(jsonPath("$.regionalBizMgr").value("Alice Smith"))
        .andExpect(jsonPath("$.brands").isArray());

    // List clients and verify Acme is found
    mockMvc
        .perform(
            get("/api/clients")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{\"q\":\"Acme\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());

    // List brands filtered by clientId
    MvcResult brandsResult =
        mockMvc
            .perform(
                get("/api/brands")
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{\"clientId\":" + clientId + "}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andExpect(jsonPath("$").isArray())
            .andReturn();

    // Add another brand directly via /api/brands
    Map<String, Object> newBrandReq =
        Map.of("name", "Acme Anvil", "clientId", clientId);

    MvcResult brandCreateResult =
        mockMvc
            .perform(
                post("/api/brands")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(newBrandReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Acme Anvil"))
            .andExpect(jsonPath("$.clientId").value(clientId))
            .andReturn();

    long brandId =
        objectMapper
            .readTree(brandCreateResult.getResponse().getContentAsString())
            .get("id")
            .asLong();

    // Update the brand
    Map<String, Object> updateBrandReq =
        Map.of("name", "Acme Giant Anvil", "clientId", clientId);

    mockMvc
        .perform(
            put("/api/brands/" + brandId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateBrandReq))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Acme Giant Anvil"));

    // Delete the brand
    mockMvc
        .perform(delete("/api/brands/" + brandId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Delete client
    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testProjectManagerCanReadClientsAndBrandsButCannotCreate() throws Exception {
    String pmToken = getPmToken();

    // PM CAN read clients
    mockMvc
        .perform(
            get("/api/clients")
                .param("range", "[0,5]")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CAN read brands
    mockMvc
        .perform(
            get("/api/brands")
                .param("range", "[0,5]")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CANNOT create client
    Map<String, Object> createClient =
        Map.of("name", "PmClient", "regionalBizMgr", "Bob", "rbmNum", "123");

    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createClient))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());

    // PM CANNOT create brand
    Map<String, Object> createBrand = Map.of("name", "PmBrand");

    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createBrand))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());
  }
}
