package com.adjectus.auditops.projectmanager;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;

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
public class ProjectManagerControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ProjectMgrRepository projectMgrRepo;
  @Autowired private PasswordEncoder passwordEncoder;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final String TEST_PM_EMAIL = "test.pm.manager@adjectus.com";

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    cleanUp();
  }

  @AfterEach
  void tearDown() {
    cleanUp();
  }

  private void cleanUp() {
    projectMgrRepo.findByEmailIgnoreCase(TEST_PM_EMAIL).ifPresent(projectMgrRepo::delete);
    projectMgrRepo.findByEmailIgnoreCase("another.pm@adjectus.com").ifPresent(projectMgrRepo::delete);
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

@Test
  void testCreateUpdateToggleActiveAndDeleteProjectManager() throws Exception {
    String token = getBusinessHeadToken();

    // 1. Create PM
    String createJson =
        """
        {
          "name": "Test PM Manager",
          "employeeCode": "PM999",
          "phoneNum": "9887766554",
          "email": "test.pm.manager@adjectus.com"
        }
        """;

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/project-managers")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.name").value("Test PM Manager"))
            .andExpect(jsonPath("$.employeeCode").value("PM999"))
            .andExpect(jsonPath("$.email").value(TEST_PM_EMAIL))
            .andExpect(jsonPath("$.role").value("ROLE_PROJECT_MANAGER"))
            .andExpect(jsonPath("$.active").value(true))
            .andReturn();

    long createdId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // 2. Get PM by ID
    mockMvc
        .perform(get("/api/project-managers/" + createdId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(createdId))
        .andExpect(jsonPath("$.name").value("Test PM Manager"))
        .andExpect(jsonPath("$.active").value(true));

    // 3. Update PM - mark inactive
    String updateInactiveJson =
        """
        {
          "name": "Test PM Manager Updated",
          "employeeCode": "PM999",
          "phoneNum": "9887766554",
          "email": "test.pm.manager@adjectus.com",
          "active": false
        }
        """;

    mockMvc
        .perform(
            put("/api/project-managers/" + createdId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateInactiveJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Test PM Manager Updated"))
            .andExpect(jsonPath("$.active").value(false));

    ProjectManager pmInDb = projectMgrRepo.findById(createdId).orElseThrow();
    assertFalse(pmInDb.getActive());

    // 4. Mark active back
    String updateActiveJson =
        """
        {
          "active": true
        }
        """;

    mockMvc
        .perform(
            put("/api/project-managers/" + createdId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateActiveJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(true));

    pmInDb = projectMgrRepo.findById(createdId).orElseThrow();
    assertTrue(pmInDb.getActive());

    // 5. Delete PM
    mockMvc
        .perform(delete("/api/project-managers/" + createdId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    assertTrue(projectMgrRepo.findById(createdId).isEmpty());
  }

  @Test
  void testListProjectManagersWithRangeAndSortIncludesIsOyo() throws Exception {
    String token = getBusinessHeadToken();

    mockMvc
        .perform(
            get("/api/project-managers")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,99]")
                .param("sort", "[\"name\",\"ASC\"]"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$[0].id").exists())
        .andExpect(jsonPath("$[0].name").exists())
        .andExpect(jsonPath("$[0].isOyo").exists());
  }
}
