package com.adjectus.auditops.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditDeleteTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private StoreRepository storeRepo;
  @Autowired private ProjectMgrRepository pmRepo;
  @Autowired private AuditSelfieRepository auditSelfieRepo;
  @Autowired private AuditQcMediaRepository auditQcMediaRepo;
  @Autowired private AuditService auditService;
  @Autowired private org.springframework.transaction.support.TransactionTemplate transactionTemplate;
  @Autowired private com.adjectus.auditops.storage.StorageService storageService;

  private Store createTestStore(Store template, String prefix) {
    Store s = new Store();
    s.setName(prefix + " Store");
    s.setCode(prefix + "-" + System.nanoTime());
    if (template != null) {
      s.setBrand(template.getBrand());
      s.setCity(template.getCity());
      s.setStoreType(template.getStoreType());
    }
    return storeRepo.saveAndFlush(s);
  }

  private byte[] createMinimalPdfBytes() throws Exception {
    try (var doc = new org.apache.pdfbox.pdmodel.PDDocument();
        var out = new java.io.ByteArrayOutputStream()) {
      doc.addPage(new org.apache.pdfbox.pdmodel.PDPage());
      doc.save(out);
      return out.toByteArray();
    }
  }

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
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
  @Transactional
  void testAuditDeletionAndCascadeRules() throws Exception {
    String pmToken = getPmToken();
    Store templateStore = storeRepo.findAll().stream().findFirst().orElseThrow();

    // 1. Delete scheduled audit succeeds and deletes its 1-to-1 Store
    Store soloStore = createTestStore(templateStore, "SOLO");
    Audit audit = new Audit();
    audit.setStore(soloStore);
    audit.setScheduledDate(LocalDate.now().plusDays(2));
    audit = auditRepo.saveAndFlush(audit);

    Long soloStoreId = soloStore.getId();
    mockMvc
        .perform(delete("/api/audits/" + audit.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    assertThat(auditRepo.findById(audit.getId())).isEmpty();
    assertThat(storeRepo.findById(soloStoreId)).isEmpty();

    // 2. Delete completed audit fails with 400
    Store completedStore = createTestStore(templateStore, "COMP");
    Audit completedAudit = new Audit();
    completedAudit.setStore(completedStore);
    completedAudit.setScheduledDate(LocalDate.now().minusDays(1));
    Completed completed = new Completed();
    completed = completedRepo.saveAndFlush(completed);
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.saveAndFlush(completedAudit);

    mockMvc
        .perform(delete("/api/audits/" + completedAudit.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
    assertThat(auditRepo.findById(completedAudit.getId())).isPresent();
    assertThat(storeRepo.findById(completedStore.getId())).isPresent();

    // 3. Deleting all audits of a PI auto-deletes the PI and its unshared S3 documents
    byte[] pdfBytes = createMinimalPdfBytes();
    String invoiceUrl =
        storageService.upload(
            new MockMultipartFile("file", "invoice.pdf", "application/pdf", pdfBytes),
            "invoices");
    String poUrl =
        storageService.upload(
            new MockMultipartFile("file", "po.pdf", "application/pdf", pdfBytes),
            "purchase-orders");
    String sharedInvoiceUrl =
        storageService.upload(
            new MockMultipartFile("file", "shared-invoice.pdf", "application/pdf", pdfBytes),
            "invoices");

    assertThat(storageService.download(invoiceUrl)).isNotEmpty();
    assertThat(storageService.download(poUrl)).isNotEmpty();
    assertThat(storageService.download(sharedInvoiceUrl)).isNotEmpty();

    ProjectManager pm = pmRepo.findByEmail("deepak.pm@adjectus.com").orElse(null);
    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-DEL-CASCADE-" + System.currentTimeMillis());
    pi.setProjectManager(pm);
    pi.setInvoiceDocumentUrl(invoiceUrl);
    pi.setPurchaseOrderDocumentUrl(poUrl);
    pi = proformaRepo.saveAndFlush(pi);

    Store piStore = createTestStore(templateStore, "PI-DEL");
    Audit audit1 = new Audit();
    audit1.setStore(piStore);
    audit1.setProforma(pi);
    audit1.setScheduledDate(LocalDate.now().plusDays(3));
    audit1 = auditRepo.saveAndFlush(audit1);

    Long piId = pi.getId();
    Long audit1Id = audit1.getId();

    mockMvc
        .perform(delete("/api/audits/" + audit1Id).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(audit1Id)).isEmpty();
    assertThat(storeRepo.findById(piStore.getId())).isEmpty();
    assertThat(proformaRepo.findById(piId)).isEmpty();
    assertThatThrownBy(() -> storageService.download(invoiceUrl))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> storageService.download(poUrl))
        .isInstanceOf(RuntimeException.class);

    // 4. Shared PI document S3 file stays intact if another PI still references it
    ProformaInvoice sharedPi1 = new ProformaInvoice();
    sharedPi1.setNumber("PI-SHARED-1-" + System.currentTimeMillis());
    sharedPi1.setProjectManager(pm);
    sharedPi1.setInvoiceDocumentUrl(sharedInvoiceUrl);
    sharedPi1 = proformaRepo.saveAndFlush(sharedPi1);

    ProformaInvoice sharedPi2 = new ProformaInvoice();
    sharedPi2.setNumber("PI-SHARED-2-" + System.currentTimeMillis());
    sharedPi2.setProjectManager(pm);
    sharedPi2.setInvoiceDocumentUrl(sharedInvoiceUrl);
    sharedPi2 = proformaRepo.saveAndFlush(sharedPi2);

    Audit sharedPiAudit1 = new Audit();
    sharedPiAudit1.setStore(createTestStore(templateStore, "SPI1"));
    sharedPiAudit1.setProforma(sharedPi1);
    sharedPiAudit1.setScheduledDate(LocalDate.now().plusDays(4));
    sharedPiAudit1 = auditRepo.saveAndFlush(sharedPiAudit1);

    Audit sharedPiAudit2 = new Audit();
    sharedPiAudit2.setStore(createTestStore(templateStore, "SPI2"));
    sharedPiAudit2.setProforma(sharedPi2);
    sharedPiAudit2.setScheduledDate(LocalDate.now().plusDays(5));
    sharedPiAudit2 = auditRepo.saveAndFlush(sharedPiAudit2);

    mockMvc
        .perform(delete("/api/audits/" + sharedPiAudit1.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    assertThat(proformaRepo.findById(sharedPi1.getId())).isEmpty();
    assertThat(storageService.download(sharedInvoiceUrl)).isNotEmpty();

    mockMvc
        .perform(delete("/api/audits/" + sharedPiAudit2.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    assertThat(proformaRepo.findById(sharedPi2.getId())).isEmpty();
    assertThatThrownBy(() -> storageService.download(sharedInvoiceUrl))
        .isInstanceOf(RuntimeException.class);

    // 5. Multiple audits cannot share the same Store (1-to-1 enforcement)
    Store exclusiveStore = createTestStore(templateStore, "EXCL");
    Audit firstAudit = new Audit();
    firstAudit.setStore(exclusiveStore);
    firstAudit.setScheduledDate(LocalDate.now().plusDays(6));
    auditRepo.saveAndFlush(firstAudit);

    Audit duplicateStoreAudit = new Audit();
    duplicateStoreAudit.setStore(exclusiveStore);
    duplicateStoreAudit.setScheduledDate(LocalDate.now().plusDays(7));
    assertThatThrownBy(() -> auditRepo.saveAndFlush(duplicateStoreAudit))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void testAuditCancellationAndResetToPending() throws Exception {
    String token = getPmToken();

    List<Audit> available =
        auditRepo.findAll().stream()
            .filter(a -> a.getCompleted() == null && a.getCancelled() == null)
            .toList();
    assertThat(available.size()).isGreaterThanOrEqualTo(2);

    Audit audit1 = available.get(0);
    Audit audit2 = available.get(1);

    // Cancel single audit
    mockMvc
        .perform(
            put("/api/audits/" + audit1.getId() + "/cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Store temporarily closed"))))
        .andExpect(status().isOk());

    Audit updated1 = auditRepo.findById(audit1.getId()).orElseThrow();
    assertThat(updated1.getCancelled()).isNotNull();

    // Bulk cancel
    mockMvc
        .perform(
            put("/api/audits/bulk-cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("ids", List.of(audit2.getId()), "reason", "Client request"))))
        .andExpect(status().isOk());

    // Reset cancelled audit to pending
    mockMvc
        .perform(
            put("/api/audits/cancelled/" + audit1.getId() + "/reset-to-pending")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    Audit resetAudit = auditRepo.findById(audit1.getId()).orElseThrow();
    assertThat(resetAudit.getCancelled()).isNull();
    assertThat(resetAudit.getScheduledDate()).isNull();
  }

  @Test
  void testS3OrphanPreventionOnDeleteReplaceAndRollback() throws Exception {
    String pmToken = getPmToken();
    Store templateStore = storeRepo.findAll().stream().findFirst().orElseThrow();

    // 1. Re-uploading a variance report deletes the old S3 object after commit
    Store replaceStore = createTestStore(templateStore, "S3-REPLACE");
    Audit replaceAudit = new Audit();
    replaceAudit.setStore(replaceStore);
    replaceAudit.setScheduledDate(LocalDate.now());
    replaceAudit = auditRepo.saveAndFlush(replaceAudit);

    var firstReport =
        new MockMultipartFile(
            "file", "var-v1.xlsx", "application/vnd.ms-excel", "v1-data".getBytes());
    var secondReport =
        new MockMultipartFile(
            "file", "var-v2.xlsx", "application/vnd.ms-excel", "v2-data".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/" + replaceAudit.getId() + "/variance-report")
                .file(firstReport)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    String firstUrl =
        auditRepo.findById(replaceAudit.getId()).orElseThrow().getCompleted().getVarianceReportUrl();
    assertThat(storageService.download(firstUrl)).isNotEmpty();

    mockMvc
        .perform(
            multipart("/api/audits/" + replaceAudit.getId() + "/variance-report")
                .file(secondReport)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    String secondUrl =
        auditRepo.findById(replaceAudit.getId()).orElseThrow().getCompleted().getVarianceReportUrl();
    assertThat(secondUrl).isNotEqualTo(firstUrl);
    assertThat(storageService.download(secondUrl)).isNotEmpty();
    assertThatThrownBy(() -> storageService.download(firstUrl))
        .isInstanceOf(RuntimeException.class);

    // 2. Rolled-back transaction cleans up newly uploaded file and keeps existing file intact
    final String[] rolledBackUploadUrl = new String[1];
    assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> {
                      try {
                        rolledBackUploadUrl[0] =
                            storageService.upload(
                                new MockMultipartFile(
                                    "file", "var-v3.xlsx", "application/vnd.ms-excel", "v3".getBytes()),
                                "variance-reports");
                        storageService.deleteIfReplaced(secondUrl, rolledBackUploadUrl[0]);
                      } catch (Exception e) {
                        throw new RuntimeException(e);
                      }
                      throw new IllegalStateException("Simulated rollback");
                    }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(storageService.download(secondUrl)).isNotEmpty();
    assertThatThrownBy(() -> storageService.download(rolledBackUploadUrl[0]))
        .isInstanceOf(RuntimeException.class);

    // 3. Deleting a non-completed audit with selfies/QC media deletes its S3 media objects
    Store mediaStore = createTestStore(templateStore, "S3-MEDIA-DEL");
    Audit mediaAudit = new Audit();
    mediaAudit.setStore(mediaStore);
    mediaAudit.setScheduledDate(LocalDate.now().plusDays(1));
    mediaAudit = auditRepo.saveAndFlush(mediaAudit);

    String selfieUrl =
        storageService.upload(
            new MockMultipartFile("file", "selfie.jpg", "image/jpeg", "selfie-bytes".getBytes()),
            "selfies");
    String qcUrl =
        storageService.upload(
            new MockMultipartFile("file", "qc.jpg", "image/jpeg", "qc-bytes".getBytes()),
            "qc-images");

    auditSelfieRepo.saveAndFlush(
        new AuditSelfie(mediaAudit, "CHECKIN", selfieUrl, "PM", 1L, "Deepak", "deepak.pm@adjectus.com"));
    auditQcMediaRepo.saveAndFlush(
        new AuditQcMedia(
            mediaAudit, "IMAGE", qcUrl, "qc.jpg", 8L, null, "PM", 1L, "Deepak", "deepak.pm@adjectus.com"));

    assertThat(storageService.download(selfieUrl)).isNotEmpty();
    assertThat(storageService.download(qcUrl)).isNotEmpty();

    mockMvc
        .perform(delete("/api/audits/" + mediaAudit.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThatThrownBy(() -> storageService.download(selfieUrl))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> storageService.download(qcUrl))
        .isInstanceOf(RuntimeException.class);

    // Cleanup committed replaceAudit + its completed & secondUrl via reset-activity -> delete
    mockMvc
        .perform(
            post("/api/audits/" + replaceAudit.getId() + "/reset-activity")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            delete("/api/audits/" + replaceAudit.getId())
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
  }
}
