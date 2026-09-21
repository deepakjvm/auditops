package com.adjectus.silver.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditorControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .apply(springSecurity())
            .build();
  }

  private String getAuditorToken(String email) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper
        .readTree(result.getResponse().getContentAsString())
        .get("token")
        .asText();
  }

  @Test
  void testAuditorProfile() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("auditor.emp@adjectus.com"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.stats.assignedCount").isNumber())
        .andExpect(jsonPath("$.stats.next7DaysCount").isNumber());
  }

  @Test
  void testNext7DaysCountEndpoint() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/next7DaysCount").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());
  }

  @Test
  void testAuditorAuditsListAndFiltering() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/audits")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  @Transactional
  void testAuditorCompleteAudit() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp =
        employeeRepository
            .findByEmailIgnoreCase("auditor.emp@adjectus.com")
            .orElseThrow();

    // Find or create an audit assigned to this employee
    List<AssignedEmployee> assignments = assignedEmpRepository.findAll();
    AssignedEmployee myAssignment =
        assignments.stream()
            .filter(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(emp.getId()))
            .findFirst()
            .orElse(null);

    Audit targetAudit;
    if (myAssignment != null) {
      targetAudit = myAssignment.getAudit();
    } else {
      Audit audit = auditRepository.findAll().get(0);
      AssignedEmployee newAssignment = new AssignedEmployee(null, audit, emp);
      assignedEmpRepository.save(newAssignment);
      targetAudit = audit;
    }

    String requestJson =
        """
        {
          "stockQty": 520,
          "stockValue": 310000,
          "date": "%s",
          "notes": "Physical count verified with store manager"
        }
        """.formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + targetAudit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.completed.stockQty").value(520))
        .andExpect(jsonPath("$.completed.stockValue").value(310000))
        .andExpect(
            jsonPath("$.completed.notes")
                .value("Physical count verified with store manager"));
  }

  @Test
  void testAuditorCannotAccessNonAssignedAudit() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/audits/999999999")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
  }

  @Test
  void testUpcomingAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/upcoming")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/auditor/upcoming/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.clientsCount").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/upcoming/groupedByClient")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testCompletedAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/completed")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/auditor/completed/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.totalStockCounted").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/completed/groupedByClient")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }
}
