package com.adjectus.auditops.config.seed;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVarRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditQcMedia;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditSelfie;
import com.adjectus.auditops.audit.AuditSelfieRepository;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.audit.CompletedRepository;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.notification.Notification;
import com.adjectus.auditops.notification.NotificationRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {
  private final ProformaSeeder proformaSeeder;
  private final CompletedSeeder completedSeeder;
  private final CitySeeder citySeeder;
  private final ClientSeeder clientSeeder;
  private final BrandSeeder brandSeeder;
  private final CancelledSeeder cancelledSeeder;
  private final FreelancerSeeder freelancerSeeder;
  private final AssignedFreelancerSeeder assignedFreelancerSeeder;
  private final AssignedEmpSeeder assignedEmpSeeder;
  private final InternalAuditorSeeder internalAuditorSeeder;
  private final VendorSeeder vendorSeeder;
  private final VariableSeeder variableSeeder;
  private final StoreTypeSeeder storeTypeSeeder;
  private final StoreSeeder storeSeeder;
  private final AuditSeeder auditSeeder;
  private final AssignedVarSeeder assignedVarSeeder;

  private final BillingSeeder billingSeeder;
  private final NotificationSeeder notificationSeeder;
  private final AuditRepository auditRepo;
  private final ProjectMgrSeeder projectMgrSeeder;

  private final BusinessHeadRepository businessHeadRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VariableRepository variableRepo;
  private final PasswordEncoder passwordEncoder;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final NotificationRepository notificationRepo;
  private final CompletedRepository completedRepo;
  private final AuditSelfieRepository auditSelfieRepo;
  private final AuditQcMediaRepository auditQcMediaRepo;

  @Transactional
  @Override
  public void run(String... args) {
    String defaultPassword = passwordEncoder.encode("password");

    if (auditRepo.count() != 0) {
      projectMgrSeeder.seedFake(3);
      projectMgrSeeder.seed();
      seedDeveloperOyoPm(defaultPassword);
      return;
    }

    // 1. Business Head record for developer (only dev BH is the BH)
    BusinessHead developerBusinessHead = new BusinessHead();
    developerBusinessHead.setName("Deepak Chauhan");
    developerBusinessHead.setEmail("deepak.bh@adjectus.com");
    developerBusinessHead.setPassword(defaultPassword);
    developerBusinessHead.setRole("ROLE_BUSINESS_HEAD");
    businessHeadRepo.save(developerBusinessHead);

    List<City> cities = citySeeder.seed();
    List<Completed> completeds = completedSeeder.seed(2000);
    List<Cancelled> cancelleds = cancelledSeeder.seed(9);
    List<Vendor> vendors = vendorSeeder.seed(25);

    // 2. Vendor Agent record for developer (external auditor, no login credentials)
    Variable developerVar = new Variable();
    developerVar.setName("Deepak Chauhan");
    developerVar.setPhoneNum("9014816328");
    developerVar.setEmail("deepak.var@adjectus.com");
    developerVar.setPassword(null);
    developerVar.setRole(null);
    developerVar.setLocation("Delhi NCR");
    if (!vendors.isEmpty()) {
      developerVar.setVendor(vendors.get(0));
    }
    developerVar = variableRepo.save(developerVar);

    List<Variable> variables = variableSeeder.seed(vendors);
    List<Variable> allVariables = new ArrayList<>();
    allVariables.add(developerVar);
    allVariables.addAll(variables);

    List<Freelancer> freelancers = freelancerSeeder.seed(50, cities);

    // 3. Internal Auditor (Employee) record for developer + 14 fake internal auditors
    InternalAuditor developerEmp = new InternalAuditor();
    developerEmp.setName("Deepak Chauhan");
    developerEmp.setEmployeeCode("ADJ0697");
    developerEmp.setPhoneNum("9014816328");
    developerEmp.setEmail("deepak.emp@adjectus.com");
    developerEmp.setPassword(defaultPassword);
    developerEmp.setRole("ROLE_AUDITOR");
    developerEmp.setLocation("Delhi NCR");
    developerEmp = internalAuditorRepo.save(developerEmp);

    List<InternalAuditor> fakeAuditors = internalAuditorSeeder.seedFake(14);
    List<InternalAuditor> allInternalAuditors = new ArrayList<>();
    allInternalAuditors.add(developerEmp);
    allInternalAuditors.addAll(fakeAuditors);

    // 4. Project Manager record for developer + 3 fake PMs
    ProjectManager developerPm = new ProjectManager();
    developerPm.setName("Deepak Chauhan");
    developerPm.setEmail("deepak.pm@adjectus.com");
    developerPm.setPassword(defaultPassword);
    developerPm.setRole("ROLE_PROJECT_MANAGER");
    developerPm = projectMgrRepo.save(developerPm);

    // Oyo Project Manager record for developer testing
    seedDeveloperOyoPm(defaultPassword);

    // 5. Unassigned Project Manager record for manual password setup testing (kept separate)
    ProjectManager manualTestPm = new ProjectManager();
    manualTestPm.setName("Deepak Chauhan");
    manualTestPm.setPhoneNum("9014816328");
    manualTestPm.setEmail("deepak.chauhan@adjectus.com");
    manualTestPm.setPassword(null);
    manualTestPm.setRole("ROLE_PROJECT_MANAGER");
    projectMgrRepo.save(manualTestPm);

    List<ProjectManager> fakePms = projectMgrSeeder.seedFake(3);
    projectMgrSeeder.seed();

    List<ProjectManager> pmsForProformas = new ArrayList<>();
    pmsForProformas.add(developerPm);
    pmsForProformas.addAll(fakePms);

    List<ProformaInvoice> proformas = proformaSeeder.seed(pmsForProformas);
    List<Client> clients = clientSeeder.seed(25);
    List<Brand> brands = brandSeeder.seed(clients);
    List<StoreType> storeTypes = storeTypeSeeder.seed();
    List<Store> stores = storeSeeder.seed(500, cities, brands, storeTypes);
    List<Audit> audits = auditSeeder.seed(completeds, cancelleds, vendors, proformas, stores);

    assignedVarSeeder.seed(audits, allVariables);
    assignedEmpSeeder.seed(audits, allInternalAuditors);
    assignedFreelancerSeeder.seed(audits, freelancers);

    // 6. Explicitly configure sample In-Review audits (submitted by auditors, awaiting PM approval)
    configureInReviewAudits(audits, developerEmp, developerVar);

    List<Audit> completedAudits =
        audits.stream()
            .filter(
                a ->
                    a.getCompleted() != null
                        && "APPROVED".equalsIgnoreCase(a.getCompleted().getStatus()))
            .toList();
    billingSeeder.seed(completedAudits, allInternalAuditors);
    notificationSeeder.seed("deepak.pm@adjectus.com");

    Notification pmNotif = new Notification();
    pmNotif.setRecipientRole("ROLE_PROJECT_MANAGER");
    pmNotif.setRecipientEmail("deepak.pm@adjectus.com");
    pmNotif.setTitle("Upcoming Audits Alert");
    pmNotif.setMessage("Audits are scheduled within the next 48 hours. Please verify auditor assignments.");
    pmNotif.setType("WARNING");
    pmNotif.setLink("/audits/unassigned");
    pmNotif.setIsRead(false);
    pmNotif.setCreatedAt(LocalDateTime.now().minusHours(1));
    notificationRepo.save(pmNotif);

    Notification inReviewNotif = new Notification();
    inReviewNotif.setRecipientRole("ROLE_PROJECT_MANAGER");
    inReviewNotif.setRecipientEmail("deepak.pm@adjectus.com");
    inReviewNotif.setTitle("Audits Awaiting Approval");
    inReviewNotif.setMessage("Audits have been submitted by auditors and are awaiting your review and approval.");
    inReviewNotif.setType("INFO");
    inReviewNotif.setLink("/audits/in-review");
    inReviewNotif.setIsRead(false);
    inReviewNotif.setCreatedAt(LocalDateTime.now().minusMinutes(30));
    notificationRepo.save(inReviewNotif);
  }

  private void configureInReviewAudits(
      List<Audit> audits, InternalAuditor developerEmp, Variable developerVar) {
    int inReviewCount = Math.min(25, audits.size());
    for (int i = 0; i < inReviewCount; i++) {
      Audit inReviewAudit = audits.get(i);
      Completed c = inReviewAudit.getCompleted();
      if (c != null) {
        c.setStatus("IN_REVIEW");
        c.setVarianceReportUploadedByAuditor(true);
        c.setSignOffCopyUploadedByAuditor(true);
        LocalDate auditDate = LocalDate.now().minusDays(i % 4);
        c.setDate(auditDate);
        c.setSubmittedAt(auditDate.atTime(17, 30).minusHours(i % 5));
        c.setApprovedAt(null);
        c.setApprovedById(null);
        c.setApprovedByEmail(null);
        c.setApprovedByName(null);
        completedRepo.save(c);

        inReviewAudit.setScheduledDate(auditDate);
        inReviewAudit.setTimeFrom(LocalTime.of(10, 0));
        inReviewAudit.setTimeTo(LocalTime.of(18, 0));
      }
    }
    auditRepo.saveAll(audits.subList(0, inReviewCount));

    // Specific auditor assignments for developer accounts across In-Review, Approved, and Scheduled audits
    if (developerEmp != null && audits.size() > 50) {
      // In-review audits assigned to developer employee auditor
      saveAssignedEmpIfNotPresent(audits.get(0), developerEmp);
      saveAssignedEmpIfNotPresent(audits.get(5), developerEmp);
      saveAssignedEmpIfNotPresent(audits.get(10), developerEmp);

      // Approved completed audit assigned to developer employee auditor (available in Billing)
      saveAssignedEmpIfNotPresent(audits.get(50), developerEmp);

      // In-review audits assigned to developer vendor agent auditor
      if (developerVar != null && developerVar.getVendor() != null) {
        audits.get(1).setVendor(developerVar.getVendor());
        assignedVarRepo.save(new AssignedVariable(null, audits.get(1), developerVar));
        audits.get(6).setVendor(developerVar.getVendor());
        assignedVarRepo.save(new AssignedVariable(null, audits.get(6), developerVar));

        // Approved completed audit assigned to developer vendor agent auditor
        audits.get(51).setVendor(developerVar.getVendor());
        assignedVarRepo.save(new AssignedVariable(null, audits.get(51), developerVar));
      }
    }

    if (developerEmp != null && audits.size() > 2004) {
      saveAssignedEmpIfNotPresent(audits.get(2004), developerEmp);
    }

    if (developerVar != null && audits.size() > 2003 && developerVar.getVendor() != null) {
      assignedVarRepo.save(new AssignedVariable(null, audits.get(2003), developerVar));
    }

    // Seed sample check-in / check-out selfies and QC media for in-review audits
    if (developerEmp != null && audits.size() > 10) {
      if (auditSelfieRepo.findByAuditOrderByCreatedAtAsc(audits.get(0)).isEmpty()) {
        auditSelfieRepo.save(
            new AuditSelfie(
                audits.get(0),
                "CHECKIN",
                "http://127.0.0.1:9000/proforma-invoices/selfies/sample-checkin-1.jpg",
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));

        auditSelfieRepo.save(
            new AuditSelfie(
                audits.get(0),
                "CHECKOUT",
                "http://127.0.0.1:9000/proforma-invoices/selfies/sample-checkout-1.jpg",
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));
      }

      if (auditQcMediaRepo.findByAuditOrderByCreatedAtAsc(audits.get(0)).isEmpty()) {
        auditQcMediaRepo.save(
            new AuditQcMedia(
                audits.get(0),
                "IMAGE",
                "http://127.0.0.1:9000/proforma-invoices/qc-media/sample-qc-image-1.jpg",
                "sample-qc-photo.jpg",
                1024L * 1024L * 2L,
                null,
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));
      }

      if (auditSelfieRepo.findByAuditOrderByCreatedAtAsc(audits.get(10)).isEmpty()) {
        auditSelfieRepo.save(
            new AuditSelfie(
                audits.get(10),
                "CHECKIN",
                "http://127.0.0.1:9000/proforma-invoices/selfies/sample-checkin-2.jpg",
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));

        auditSelfieRepo.save(
            new AuditSelfie(
                audits.get(10),
                "CHECKOUT",
                "http://127.0.0.1:9000/proforma-invoices/selfies/sample-checkout-2.jpg",
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));
      }

      if (auditQcMediaRepo.findByAuditOrderByCreatedAtAsc(audits.get(10)).isEmpty()) {
        auditQcMediaRepo.save(
            new AuditQcMedia(
                audits.get(10),
                "IMAGE",
                "http://127.0.0.1:9000/proforma-invoices/qc-media/sample-qc-image-2.jpg",
                "sample-qc-photo.jpg",
                1024L * 1024L * 3L,
                null,
                "EMPLOYEE",
                developerEmp.getId(),
                developerEmp.getName(),
                developerEmp.getEmail()));
      }
    }
  }

  private void saveAssignedEmpIfNotPresent(Audit audit, InternalAuditor emp) {
    if (audit == null || emp == null) return;
    boolean exists =
        assignedEmpRepo.findByAuditIn(List.of(audit)).stream()
            .anyMatch(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(emp.getId()));
    if (!exists) {
      assignedEmpRepo.save(new AssignedEmployee(null, audit, emp));
    }
  }

  private void seedDeveloperOyoPm(String defaultPassword) {
    projectMgrRepo
        .findByEmailIgnoreCase("deepak.oyo@adjectus.com")
        .ifPresentOrElse(
            existing -> {
              existing.setIsOyo(true);
              if (existing.getPassword() == null || existing.getPassword().isBlank()) {
                existing.setPassword(defaultPassword);
              }
              projectMgrRepo.save(existing);
            },
            () -> {
              ProjectManager pm = new ProjectManager();
              pm.setName("Deepak Chauhan");
              pm.setEmail("deepak.oyo@adjectus.com");
              pm.setPhoneNum("9014816328");
              pm.setPassword(defaultPassword);
              pm.setRole("ROLE_PROJECT_MANAGER");
              pm.setIsOyo(true);
              pm.setActive(true);
              projectMgrRepo.save(pm);
            });
  }
}
