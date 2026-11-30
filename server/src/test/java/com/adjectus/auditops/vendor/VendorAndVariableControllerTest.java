package com.adjectus.auditops.vendor;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class VendorAndVariableControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private com.adjectus.auditops.audit.AssignedAgentRepository assignedAgentRepo;
  @Autowired private com.adjectus.auditops.audit.AuditRepository auditRepo;
  @Autowired private com.adjectus.auditops.freelancer.FreelancerRepository freelancerRepo;
  @Autowired private com.adjectus.auditops.audit.AssignedFreelancerRepository assignedFreelancerRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getBusinessHeadToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.bh@adjectus.com", "password", "password");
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
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

@Test
  void testBusinessHeadCanCreateVendorWithInitialVariablesAndManageThem() throws Exception {
    String token = getBusinessHeadToken();

    // Create vendor with 2 initial vendor agents
    Map<String, Object> vendorReq =
        Map.of(
            "name",
            "Apex Auditing Solutions",
            "phoneNum",
            "+91 9123456780",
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

    // Create vendor without phone number
    Map<String, Object> vendorNoPhoneReq = Map.of("name", "Vendor No Phone");
    MvcResult noPhoneRes =
        mockMvc
            .perform(
                post("/api/vendors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(vendorNoPhoneReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Vendor No Phone"))
            .andReturn();

    long noPhoneVendorId =
        objectMapper.readTree(noPhoneRes.getResponse().getContentAsString()).get("id").asLong();

    // Create vendor agent without phone number
    Map<String, Object> varNoPhoneReq =
        Map.of("name", "Agent No Phone", "vendorId", noPhoneVendorId);
    mockMvc
        .perform(
            post("/api/variables")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(varNoPhoneReq))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("Agent No Phone"));

    mockMvc
        .perform(
            delete("/api/vendors/" + noPhoneVendorId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

@Test
  void testFreelancerCrudValidationAndCompletedAuditsDelete() throws Exception {
    String pmToken = getPmToken();

    // 1. Missing name -> 400
    Map<String, Object> noName = Map.of("phoneNum", "9876543210");
    mockMvc
        .perform(
            post("/api/freelancers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noName))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 2. Missing phoneNum -> 400
    Map<String, Object> noPhone = Map.of("name", "Free Guy");
    mockMvc
        .perform(
            post("/api/freelancers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noPhone))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 3. Missing fee -> 400
    Map<String, Object> noFee = Map.of("name", "Free Guy", "phoneNum", "9876543210");
    mockMvc
        .perform(
            post("/api/freelancers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noFee))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 4. Create valid freelancer with location and fee
    Map<String, Object> validFl =
        Map.of(
            "name", "Free Auditor",
            "phoneNum", "9123456789",
            "location", "Chennai",
            "fee", 2500);

    MvcResult res =
        mockMvc
            .perform(
                post("/api/freelancers")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validFl))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Free Auditor"))
            .andExpect(jsonPath("$.location").value("Chennai"))
            .andExpect(jsonPath("$.fee").value(2500))
            .andReturn();

    long flId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

    // 4. Update freelancer location and fee
    Map<String, Object> updateFl = Map.of("location", "Coimbatore", "fee", 3000);
    mockMvc
        .perform(
            put("/api/freelancers/" + flId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateFl))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.location").value("Coimbatore"))
        .andExpect(jsonPath("$.fee").value(3000));

    // 5. Link to a completed audit
    var completedAudits = auditRepo.findByCompletedIsNotNull();
    assertFalse(completedAudits.isEmpty());
    com.adjectus.auditops.audit.Audit compAudit = completedAudits.get(0);

    com.adjectus.auditops.freelancer.Freelancer flEntity = freelancerRepo.findById(flId).orElseThrow();
    assignedFreelancerRepo.save(
        new com.adjectus.auditops.audit.AssignedFreelancer(null, compAudit, flEntity));

    // 6. hasCompletedAudits should be true
    mockMvc
        .perform(get("/api/freelancers/" + flId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCompletedAudits").value(true));

    // 7. Attempting to delete must fail with 400 Bad Request
    mockMvc
        .perform(delete("/api/freelancers/" + flId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
  }
}
