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
  @Autowired private com.adjectus.auditops.audit.AssignedVarRepository assignedVarRepo;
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
  }

  @Test
  void testProjectManagerCanManageVendorsAndVariables() throws Exception {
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

    // PM CAN create vendor
    Map<String, Object> createVendor =
        Map.of(
            "name", "PmVendor Solutions",
            "phoneNum", "9123456780",
            "variables",
            List.of(
                Map.of("name", "PM Agent 1", "phoneNum", "9111111110"),
                Map.of("name", "PM Agent 2", "phoneNum", "9111111120")));

    MvcResult pmVendorResult =
        mockMvc
            .perform(
                post("/api/vendors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(createVendor))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("PmVendor Solutions"))
            .andExpect(jsonPath("$.createdAt").isNotEmpty())
            .andExpect(jsonPath("$.createdByName").isNotEmpty())
            .andReturn();

    long pmVendorId =
        objectMapper
            .readTree(pmVendorResult.getResponse().getContentAsString())
            .get("id")
            .asLong();

    // PM CAN edit vendor
    Map<String, Object> updateVendor =
        Map.of(
            "name", "PmVendor Solutions Updated",
            "phoneNum", "9123456789");

    mockMvc
        .perform(
            put("/api/vendors/" + pmVendorId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateVendor))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("PmVendor Solutions Updated"))
        .andExpect(jsonPath("$.phoneNum").value("9123456789"));

    // PM can search vendor by phone number
    mockMvc
        .perform(
            get("/api/vendors")
                .param("filter", "{\"q\":\"9123456789\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("PmVendor Solutions Updated"));

    // PM CAN delete vendor if no agents completed audits
    mockMvc
        .perform(delete("/api/vendors/" + pmVendorId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CAN create variable
    List<Vendor> vendors = vendorRepo.findAll();
    assertFalse(vendors.isEmpty());
    Long vId = vendors.get(0).getId();

    Map<String, Object> createVar =
        Map.of(
            "name", "PmVar",
            "phoneNum", "9876543210",
            "vendorId", vId,
            "location", "Delhi");

    mockMvc
        .perform(
            post("/api/variables")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createVar))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("PmVar"))
        .andExpect(jsonPath("$.location").value("Delhi"));
  }

  @Autowired private com.adjectus.auditops.config.seed.VendorSeeder vendorSeeder;

  @Test
  void testVendorDocumentsAndUpload() throws Exception {
    String token = getBusinessHeadToken();

    // 1. Dedicated upload endpoint
    org.springframework.mock.web.MockMultipartFile sampleDoc =
        new org.springframework.mock.web.MockMultipartFile(
            "file", "agreement.pdf", "application/pdf", "dummy pdf content".getBytes());

    MvcResult uploadResult =
        mockMvc
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(
                        "/api/vendors/upload")
                    .file(sampleDoc)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.url").isNotEmpty())
            .andReturn();

    String uploadedUrl =
        objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("url").asText();
    org.junit.jupiter.api.Assertions.assertNotNull(uploadedUrl);

    // 2. Create vendor with agreementUrl and commercialUrl
    Map<String, Object> vendorReq =
        Map.of(
            "name",
            "Contracted Vendor Ltd",
            "phoneNum",
            "+91 9888877777",
            "agreementUrl",
            uploadedUrl,
            "commercialUrl",
            uploadedUrl);

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/vendors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(vendorReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.agreementUrl").value(uploadedUrl))
            .andExpect(jsonPath("$.commercialUrl").value(uploadedUrl))
            .andReturn();

    long vendorId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // 3. Verify getOne returns the document URLs
    mockMvc
        .perform(get("/api/vendors/" + vendorId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.agreementUrl").value(uploadedUrl))
        .andExpect(jsonPath("$.commercialUrl").value(uploadedUrl));

    // 4. Verify VendorSeeder sets agreementUrl and commercialUrl
    List<Vendor> seeded = vendorSeeder.seed(1);
    org.junit.jupiter.api.Assertions.assertFalse(seeded.isEmpty());
    org.junit.jupiter.api.Assertions.assertNotNull(seeded.get(0).getAgreementUrl());
    org.junit.jupiter.api.Assertions.assertNotNull(seeded.get(0).getCommercialUrl());
    org.junit.jupiter.api.Assertions.assertTrue(
        seeded.get(0).getAgreementUrl().contains("temp2.pdf"));
  }

  @Test
  void testVariableMandatoryValidationAndCompletedAuditsDelete() throws Exception {
    String pmToken = getPmToken();
    List<Vendor> vendors = vendorRepo.findAll();
    assertFalse(vendors.isEmpty());
    Long vId = vendors.get(0).getId();

    // 1. Missing name -> 400
    Map<String, Object> noName = Map.of("phoneNum", "9876543210", "vendorId", vId);
    mockMvc
        .perform(
            post("/api/variables")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noName))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 2. Missing phoneNum -> 400
    Map<String, Object> noPhone = Map.of("name", "Test Var", "vendorId", vId);
    mockMvc
        .perform(
            post("/api/variables")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noPhone))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 3. Create valid variable
    Map<String, Object> validVar =
        Map.of(
            "name", "Audit Lock Var",
            "phoneNum", "9876543219",
            "vendorId", vId,
            "location", "Hyderabad");

    MvcResult res =
        mockMvc
            .perform(
                post("/api/variables")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validVar))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andReturn();

    long varId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

    // 4. Before having completed audits, verify hasCompletedAudits is false
    mockMvc
        .perform(get("/api/variables/" + varId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCompletedAudits").value(false));

    // 5. Link to a completed audit
    var completedAudits = auditRepo.findByCompletedIsNotNull();
    assertFalse(completedAudits.isEmpty());
    com.adjectus.auditops.audit.Audit compAudit = completedAudits.get(0);

    Variable varEntity = variableRepo.findById(varId).orElseThrow();
    assignedVarRepo.save(new com.adjectus.auditops.audit.AssignedVariable(null, compAudit, varEntity));

    // 6. Now hasCompletedAudits should be true
    mockMvc
        .perform(get("/api/variables/" + varId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCompletedAudits").value(true));

    // 7. Attempting to delete must fail with 400 Bad Request
    mockMvc
        .perform(delete("/api/variables/" + varId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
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

  @Test
  void testVendorDeletionBlockedWhenAgentCompletedAuditAndLastUsedDate() throws Exception {
    String pmToken = getPmToken();

    // 1. Create a vendor with an agent
    Map<String, Object> vendorReq =
        Map.of(
            "name", "Delta Audits Private Ltd",
            "phoneNum", "9876543211",
            "variables", List.of(Map.of("name", "Delta Agent", "phoneNum", "9876543212")));

    MvcResult res =
        mockMvc
            .perform(
                post("/api/vendors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(vendorReq))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdByName").isNotEmpty())
            .andExpect(jsonPath("$.hasCompletedAudits").value(false))
            .andReturn();

    long vendorId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

    // Get the created agent
    Vendor v = vendorRepo.findById(vendorId).orElseThrow();
    assertFalse(v.getVariables().isEmpty());
    Variable agent = v.getVariables().get(0);

    // 2. Link the agent to a completed audit
    var completedAudits = auditRepo.findByCompletedIsNotNull();
    assertFalse(completedAudits.isEmpty());
    com.adjectus.auditops.audit.Audit compAudit = completedAudits.get(0);

    assignedVarRepo.save(new com.adjectus.auditops.audit.AssignedVariable(null, compAudit, agent));

    // 3. Now vendor getOne should reflect hasCompletedAudits = true and lastUsedForAuditingDate
    mockMvc
        .perform(get("/api/vendors/" + vendorId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCompletedAudits").value(true))
        .andExpect(jsonPath("$.lastUsedForAuditingDate").isNotEmpty());

    // 4. Attempting to delete vendor must fail with 400 Bad Request
    mockMvc
        .perform(delete("/api/vendors/" + vendorId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
  }
}

